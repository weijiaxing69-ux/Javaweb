package cn.edu.bjfu.senzhi.modules.identity.service;

import java.util.*;
import cn.edu.bjfu.senzhi.modules.identity.dto.RegisterRequest;
import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.mapper.RoleMapper;
import cn.edu.bjfu.senzhi.modules.identity.mapper.UserMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import cn.edu.bjfu.senzhi.modules.identity.dto.LoginRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import cn.edu.bjfu.senzhi.modules.identity.dto.ExpertApplicationRequest;
import cn.edu.bjfu.senzhi.modules.identity.dto.ExpertApplicationReviewRequest;
import cn.edu.bjfu.senzhi.modules.identity.dto.UpdateProfileRequest;
import cn.edu.bjfu.senzhi.modules.identity.dto.ChangePasswordRequest;
import cn.edu.bjfu.senzhi.modules.identity.dto.ResetPasswordRequest;
import cn.edu.bjfu.senzhi.modules.identity.entity.ExpertApplication;
import cn.edu.bjfu.senzhi.modules.identity.entity.ExpertProfile;
import cn.edu.bjfu.senzhi.modules.identity.vo.AdminUserVO;
import cn.edu.bjfu.senzhi.modules.identity.mapper.ExpertApplicationMapper;
import cn.edu.bjfu.senzhi.modules.identity.mapper.ExpertProfileMapper;
import java.time.LocalDateTime;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final ExpertApplicationMapper expertApplicationMapper;
    private final ExpertProfileMapper expertProfileMapper;

    public AuthService(
            UserMapper userMapper,
            RoleMapper roleMapper,
            ExpertApplicationMapper expertApplicationMapper,
            ExpertProfileMapper expertProfileMapper) {

        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.expertApplicationMapper = expertApplicationMapper;
        this.expertProfileMapper = expertProfileMapper;
    }

    @Transactional
    public User register(RegisterRequest request) {
        // TODO 判断账号是否存在
        if (userMapper.findByUsername(request.username()) != null) {
            throw new IllegalArgumentException("账号已存在");
        }
        // TODO 不存在的话直接创建User对象 插入数据库 并且给用户分配普通用户角色
        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(
                passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName());
        user.setEmail(request.email());
        user.setStatus("ACTIVE");

        userMapper.insert(user);
        // TODO 找到普通用户角色的id 并且插入user_role表 先找到这个人对应的角色
        Long roleId = roleMapper.findIdByRoleCode("REGISTERED_USER");
        if (roleId == null) {
            throw new IllegalStateException("普通用户角色不存在");
        }

        roleMapper.insertUserRole(
                user.getId(),
                roleId,
                user.getId());

        return user;
    }

    // 用户登录
    public User login(LoginRequest request) {
        User user = userMapper.findByUsername(request.getUsername());
        // 判断是否未空
        if (user == null) {
            throw new IllegalArgumentException("账号不存在");
        }
        // 判断密码是否正确
        boolean passwordCorrect = passwordEncoder.matches(
                request.getPassword(),
                user.getPasswordHash());
        if (!passwordCorrect) {
            throw new IllegalArgumentException("密码不正确");
        }
        // 看账号是否可以使用
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new IllegalArgumentException("账号当前不可用");
        }
        // 返回结果
        return user;
    }

    // 通过ID查询用户
    public User findById(Long id) {
        return userMapper.findById(id);
    }

    /**
     * 忘记密码：账号与注册邮箱匹配后允许设置新密码。
     * 密码更新会递增 auth_version，使该账号已有会话立即失效。
     */
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String username = request.username() == null ? "" : request.username().trim();
        String email = request.email() == null ? "" : request.email().trim();
        if (username.isEmpty() || email.isEmpty()) {
            throw new IllegalArgumentException("请输入账号与注册邮箱");
        }
        User user = userMapper.findByUsername(username);
        // 账号不存在、未填写邮箱或邮箱不匹配时给出同一提示，避免泄露账号是否存在。
        if (user == null || user.getEmail() == null || !user.getEmail().equalsIgnoreCase(email)) {
            throw new IllegalArgumentException("账号与注册邮箱不匹配");
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new IllegalArgumentException("账号当前不可用，请联系管理员");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("新密码不能与原密码相同");
        }
        int updated = userMapper.updatePasswordAndAuthVersion(
                user.getId(), passwordEncoder.encode(request.newPassword()));
        if (updated != 1) {
            throw new IllegalStateException("密码未能保存");
        }
    }

    /** 更新当前用户自己的显示名称和邮箱。 */
    @Transactional
    public User updateMyProfile(Long userId, UpdateProfileRequest request) {
        User current = requireActiveUser(userId);
        String displayName = request.displayName().trim();
        String email = request.email() == null || request.email().isBlank()
                ? null
                : request.email().trim();

        if (email != null) {
            User emailOwner = userMapper.findByEmail(email);
            if (emailOwner != null && !emailOwner.getId().equals(userId)) {
                throw new IllegalArgumentException("该邮箱已被其他账号使用");
            }
        }

        int updated = userMapper.updateProfile(userId, displayName, email);
        if (updated != 1) {
            throw new IllegalStateException("个人资料未能保存");
        }
        return userMapper.findById(current.getId());
    }

    /** 验证原密码后修改密码，并递增 auth_version 使所有旧会话失效。 */
    @Transactional
    public void changeMyPassword(Long userId, ChangePasswordRequest request) {
        User user = requireActiveUser(userId);
        if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("原密码不正确");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("新密码不能与原密码相同");
        }

        int updated = userMapper.updatePasswordAndAuthVersion(
                userId,
                passwordEncoder.encode(request.newPassword()));
        if (updated != 1) {
            throw new IllegalStateException("密码未能保存");
        }
    }

    /** 管理员启用或禁用账号；状态变化会使目标用户已有会话失效。 */
    @Transactional
    public void updateUserStatus(Long operatorId, Long targetUserId, String status) {
        requireAdministrator(operatorId);
        User operator = requireActiveUser(operatorId);
        User target = requireExistingUser(targetUserId);

        if (operatorId.equals(targetUserId) && "DISABLED".equals(status)) {
            throw new IllegalArgumentException("不能禁用当前登录的管理员账号");
        }
        if (roleMapper.existsUserRole(targetUserId, "SUPER_ADMIN")) {
            throw new IllegalArgumentException("不能通过此接口禁用超级管理员账号");
        }
        if (roleMapper.existsUserRole(targetUserId, "SYSTEM_ADMIN")
                && !roleMapper.existsUserRole(operatorId, "SUPER_ADMIN")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "只有超级管理员可以启用或禁用系统管理员账号");
        }
        if (target.getStatus().equals(status)) {
            return;
        }

        int updated = userMapper.updateStatusAndAuthVersion(targetUserId, status);
        if (updated != 1) {
            throw new IllegalStateException("账号状态未能更新");
        }
    }

    /** 返回管理员账号管理页面需要的用户信息和角色。 */
    public List<AdminUserVO> findUsersForAdministration(Long operatorId) {
        requireAdministrator(operatorId);
        return userMapper.findAllForAdministration().stream()
                .map(user -> new AdminUserVO(
                        user.getId(),
                        user.getUsername(),
                        user.getDisplayName(),
                        user.getEmail(),
                        user.getStatus(),
                        findRoleCodes(user.getId())))
                .toList();
    }

    /** 授予角色。超级管理员角色只能通过受控初始化流程创建。 */
    @Transactional
    public void grantRole(Long operatorId, Long targetUserId, String roleCode) {
        requireAdministrator(operatorId);
        User operator = requireActiveUser(operatorId);
        requireExistingUser(targetUserId);
        requireMutableRole(operator, roleCode);

        Long roleId = roleMapper.findIdByRoleCode(roleCode);
        if (roleId == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "角色不存在");
        }
        if (roleMapper.existsUserRole(targetUserId, roleCode)) {
            return;
        }

        roleMapper.insertUserRole(targetUserId, roleId, operatorId);
        increaseAuthVersion(targetUserId);
    }

    /** 撤销角色。基本注册角色和超级管理员角色不允许通过普通管理接口撤销。 */
    @Transactional
    public void revokeRole(Long operatorId, Long targetUserId, String roleCode) {
        requireAdministrator(operatorId);
        User operator = requireActiveUser(operatorId);
        requireExistingUser(targetUserId);
        if(!"EXPERT".equals(roleCode)) requireMutableRole(operator, roleCode);

        if (operatorId.equals(targetUserId)
                && ("SYSTEM_ADMIN".equals(roleCode) || "SUPER_ADMIN".equals(roleCode))) {
            throw new IllegalArgumentException("不能撤销当前登录管理员自己的管理角色");
        }
        if ("REGISTERED_USER".equals(roleCode)) {
            throw new IllegalArgumentException("不能通过此接口撤销基本注册用户角色");
        }

        int deleted = roleMapper.deleteUserRole(targetUserId, roleCode);
        if (deleted == 0) {
            throw new IllegalArgumentException("该用户没有此角色");
        }
        increaseAuthVersion(targetUserId);
    }

    private User requireActiveUser(Long userId) {
        User user = userMapper.findById(userId);
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号当前不可用，请重新登录");
        }
        return user;
    }

    private User requireExistingUser(Long userId) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private void requireMutableRole(User operator, String roleCode) {
        if ("EXPERT".equals(roleCode)) {
            throw new IllegalArgumentException(
                    "EXPERT 角色只能通过专家申请审核授予或调整");
        }
        if ("SUPER_ADMIN".equals(roleCode)) {
            throw new IllegalArgumentException("SUPER_ADMIN 只能通过受控初始化流程授予或调整");
        }
        if ("SYSTEM_ADMIN".equals(roleCode)
                && !roleMapper.existsUserRole(operator.getId(), "SUPER_ADMIN")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "只有超级管理员可以授予或撤销系统管理员角色");
        }
    }

    private void increaseAuthVersion(Long userId) {
        if (userMapper.increaseAuthVersion(userId) != 1) {
            throw new IllegalStateException("账号授权版本未能更新");
        }
    }

    @Transactional
    public ExpertApplication submitExpertApplication(
            Long userId,
            ExpertApplicationRequest request) {
        // 提交前重新检查申请人的账号是否有效
        User user = userMapper.findById(userId);

        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "账号当前不可用，请重新登录");
        }
        // 查询当前用户最近一次申请
        ExpertApplication latest = expertApplicationMapper.findLatestByUserId(userId);

        // 如果已经有待审核申请，不能重复提交
        if (latest != null && "PENDING".equals(latest.getStatus())) {
            throw new IllegalArgumentException("已有申请正在审核中");
        }

        // 查询该用户下一次申请批次
        Integer nextApplicationNo = expertApplicationMapper.findNextApplicationNo(userId);

        ExpertApplication application = new ExpertApplication();
        application.setUserId(userId);
        application.setApplicationNo(nextApplicationNo);
        application.setDirection(request.getDirection().trim());
        application.setBiography(request.getBiography());
        application.setStatus("PENDING");

        // 保存申请，审核字段暂时为空
        expertApplicationMapper.insert(application);

        return application;
    }

    // 查询当前用户最近一次专家认证申请
    public ExpertApplication findLatestExpertApplication(Long userId) {
        return expertApplicationMapper.findLatestByUserId(userId);
    }

    /**
     * 查询用户审核通过后的当前专家资料。
     * 专家资料与申请记录分开保存；没有审核通过记录的用户不能取得专家资料。
     */
    public ExpertProfile findMyExpertProfile(Long userId) {
        User user = userMapper.findById(userId);

        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "账号当前不可用，请重新登录");
        }

        ExpertProfile profile = expertProfileMapper.findByUserId(userId);
        if (profile == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "当前用户还不是专家");
        }

        return profile;
    }

    // 管理员查询待审核的专家申请。
    public List<ExpertApplication> findPendingExpertApplications(Long reviewerId) {
        requireAdministrator(reviewerId);
        return expertApplicationMapper.findPendingApplications();
    }

    // 审核申请；审核状态、专家资料和 EXPERT 角色在同一事务中处理。
    @Transactional
    public ExpertApplication reviewExpertApplication(
            Long applicationId,
            Long reviewerId,
            ExpertApplicationReviewRequest request) {

        requireAdministrator(reviewerId);

        ExpertApplication application = expertApplicationMapper.findById(applicationId);
        if (application == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "专家申请不存在");
        }
        if (!"PENDING".equals(application.getStatus())) {
            throw new IllegalArgumentException("该申请已审核，不能重复处理");
        }

        int updated = expertApplicationMapper.review(
                applicationId,
                reviewerId,
                request.getDecision(),
                request.getReviewNote());
        if (updated != 1) {
            throw new IllegalArgumentException("申请状态已变化，请刷新后重试");
        }

        if ("APPROVED".equals(request.getDecision())) {
            ExpertProfile profile = expertProfileMapper.findByUserId(application.getUserId());
            if (profile == null) {
                profile = new ExpertProfile();
                profile.setUserId(application.getUserId());
                profile.setDirection(application.getDirection());
                profile.setBiography(application.getBiography());
                profile.setStatus("ACTIVE");
                profile.setLastApprovedApplicationId(application.getId());
                profile.setApprovedAt(LocalDateTime.now());
                expertProfileMapper.insert(profile);
            } else {
                profile.setDirection(application.getDirection());
                profile.setBiography(application.getBiography());
                profile.setStatus("ACTIVE");
                profile.setLastApprovedApplicationId(application.getId());
                profile.setApprovedAt(LocalDateTime.now());
                expertProfileMapper.update(profile);
            }

            Long expertRoleId = roleMapper.findIdByRoleCode("EXPERT");
            if (expertRoleId == null) {
                throw new IllegalStateException("EXPERT 角色未配置");
            }
            if (!roleMapper.existsUserRole(application.getUserId(), "EXPERT")) {
                roleMapper.insertUserRole(application.getUserId(), expertRoleId, reviewerId);
            }
        }

        application.setStatus(request.getDecision());
        application.setReviewedBy(reviewerId);
        application.setReviewedAt(LocalDateTime.now());
        application.setReviewNote(request.getReviewNote());
        return application;
    }

    // 仅系统管理员或超级管理员可以查看并审核专家申请。
    private void requireAdministrator(Long userId) {
        if (!hasRole(userId, "SYSTEM_ADMIN") && !hasRole(userId, "SUPER_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "没有审核权限");
        }
    }

    // 查询当前用户是否已经是专家
    public boolean hasRole(Long userId, String roleCode) {
        return roleMapper.existsUserRole(userId, roleCode);
    }

    // 检查用户是否是某个角色 不是就要抛出异常
    public void requireRole(Long userId, String roleCode) {
        if (!hasRole(userId, roleCode)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "没有访问该权限的功能");
        }
    }

    // 根据用户ID查询该用户的所有的角色编码
    public List<String> findRoleCodes(Long userId) {
        return roleMapper.findRoleCodesByUserId(userId);
    }
}
