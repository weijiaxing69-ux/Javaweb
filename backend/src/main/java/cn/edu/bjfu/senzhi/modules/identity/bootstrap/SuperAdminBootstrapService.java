package cn.edu.bjfu.senzhi.modules.identity.bootstrap;

import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.mapper.RoleMapper;
import cn.edu.bjfu.senzhi.modules.identity.mapper.UserMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** 仅供 bootstrap-admin 专用 profile 调用的首位超级管理员初始化服务。 */
@Service
@Profile("bootstrap-admin")
public class SuperAdminBootstrapService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public SuperAdminBootstrapService(UserMapper userMapper, RoleMapper roleMapper) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
    }

    /**
     * 创建指定的首位超级管理员。已存在的普通账号不会被自动升级。
     */
    @Transactional
    public boolean createFirstSuperAdmin(
            String username,
            String rawPassword,
            String displayName) {

        if (!StringUtils.hasText(username) || username.length() > 64) {
            throw new IllegalArgumentException("初始化管理员账号不能为空且不能超过64个字符");
        }
        if (rawPassword == null || rawPassword.length() < 12 || rawPassword.length() > 64) {
            throw new IllegalArgumentException("初始化管理员密码长度必须为12到64个字符");
        }
        if (!StringUtils.hasText(displayName) || displayName.length() > 80) {
            throw new IllegalArgumentException("管理员显示名称不能为空且不能超过80个字符");
        }

        User existing = userMapper.findByUsername(username);
        if (existing != null) {
            if (roleMapper.existsUserRole(existing.getId(), "SUPER_ADMIN")) {
                return false;
            }
            throw new IllegalStateException("该账号已存在但不是超级管理员；为避免越权升级，初始化已停止");
        }

        Long superAdminRoleId = roleMapper.findIdByRoleCode("SUPER_ADMIN");
        if (superAdminRoleId == null) {
            throw new IllegalStateException("SUPER_ADMIN 角色不存在，请先导入基础角色种子数据");
        }

        User administrator = new User();
        administrator.setUsername(username);
        administrator.setPasswordHash(passwordEncoder.encode(rawPassword));
        administrator.setDisplayName(displayName);
        administrator.setStatus("ACTIVE");
        userMapper.insert(administrator);

        // 首位管理员由离线初始化流程创建；granted_by 是必填外键，记录初始化账号自身。
        roleMapper.insertUserRole(
                administrator.getId(),
                superAdminRoleId,
                administrator.getId());

        return true;
    }
}
