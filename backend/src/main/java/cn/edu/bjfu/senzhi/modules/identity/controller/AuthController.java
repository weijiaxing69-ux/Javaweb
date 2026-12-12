package cn.edu.bjfu.senzhi.modules.identity.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.identity.dto.RegisterRequest;
import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.service.AuthService;
import cn.edu.bjfu.senzhi.modules.identity.dto.LoginRequest;
import cn.edu.bjfu.senzhi.modules.identity.dto.ResetPasswordRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import cn.edu.bjfu.senzhi.modules.identity.vo.UserVO;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import cn.edu.bjfu.senzhi.modules.identity.dto.ExpertApplicationRequest;
import cn.edu.bjfu.senzhi.modules.identity.dto.UpdateProfileRequest;
import cn.edu.bjfu.senzhi.modules.identity.dto.ChangePasswordRequest;
import cn.edu.bjfu.senzhi.modules.identity.entity.ExpertApplication;
import cn.edu.bjfu.senzhi.modules.identity.entity.ExpertProfile;
import cn.edu.bjfu.senzhi.common.security.LoginUserSupport;
import cn.edu.bjfu.senzhi.common.security.IdentitySessionSupport;

// 处理HTTP类 并且返回JSON
@RestController
@RequestMapping("/api/identity/auth")
public class AuthController {
    private final LoginUserSupport loginUserSupport;
    private final AuthService authService;
    private final IdentitySessionSupport identitySessionSupport;

    public AuthController(
            AuthService authService,
            LoginUserSupport loginUserSupport,
            IdentitySessionSupport identitySessionSupport) {
        this.authService = authService;
        this.loginUserSupport = loginUserSupport;
        this.identitySessionSupport = identitySessionSupport;

    }

    @PostMapping("/register")
    public ApiResponse<UserVO> register(
            @Valid @RequestBody RegisterRequest request) {

        User user = authService.register(request);

        UserVO userVO = new UserVO(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getEmail(),
                // 从数据库查询角色编码，作为第五个构造参数传入。
                authService.findRoleCodes(user.getId()));

        return ApiResponse.ok(userVO);
    }

    @PostMapping("/login")
    public ApiResponse<UserVO> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        User user = authService.login(request);

        identitySessionSupport.establish(httpRequest, user);

        UserVO userVO = new UserVO(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getEmail(),
                // 登录响应同时返回角色，供前端显示对应菜单。
                authService.findRoleCodes(user.getId()));

        return ApiResponse.ok(userVO);
    }

    @GetMapping("/me")
    public ApiResponse<UserVO> me(HttpServletRequest request) {

        // 统一获取当前登录用户
        User user = loginUserSupport.requireLogin(request);

        // 查询该用户的全部角色
        UserVO userVO = new UserVO(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getEmail(),
                authService.findRoleCodes(user.getId()));

        return ApiResponse.ok(userVO);
    }

    /** 修改当前登录用户自己的显示名称和邮箱。 */
    @PutMapping("/me")
    public ApiResponse<UserVO> updateMyProfile(
            @Valid @RequestBody UpdateProfileRequest profileRequest,
            HttpServletRequest request) {
        User current = loginUserSupport.requireLogin(request);
        User updated = authService.updateMyProfile(current.getId(), profileRequest);
        UserVO userVO = new UserVO(
                updated.getId(),
                updated.getUsername(),
                updated.getDisplayName(),
                updated.getEmail(),
                authService.findRoleCodes(updated.getId()));
        return ApiResponse.ok(userVO);
    }

    /** 修改当前用户密码；密码版本更新后立即销毁当前 Session。 */
    @PutMapping("/me/password")
    public ApiResponse<Void> changeMyPassword(
            @Valid @RequestBody ChangePasswordRequest passwordRequest,
            HttpServletRequest request) {
        User current = loginUserSupport.requireLogin(request);
        authService.changeMyPassword(current.getId(), passwordRequest);
        request.getSession(false).invalidate();
        return ApiResponse.ok(null);
    }

    /** 忘记密码：账号 + 注册邮箱通过后设置新密码。 */
    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        // 得到当前会话
        HttpSession session = request.getSession(false);
        // 只销毁已有会话；未登录请求不创建新的 Session。
        if (session != null) {
            session.invalidate();
        }
        // 返回空数据
        return ApiResponse.ok(null);
    }

    @PostMapping("/expert-applications")
    public ApiResponse<ExpertApplication> submitExpertApplication(
            @Valid @RequestBody ExpertApplicationRequest request,
            HttpServletRequest httpRequest) {

        // 统一检查登录状态，并取得当前用户
        User user = loginUserSupport.requireLogin(httpRequest);

        ExpertApplication application = authService.submitExpertApplication(user.getId(), request);

        return ApiResponse.ok(application);
    }

    // 获取当前登录用户最近一次专家认证申请
    @GetMapping("/expert-applications/me")
    public ApiResponse<ExpertApplication> getMyLatestExpertApplication(
            HttpServletRequest httpRequest) {

        // 统一检查登录状态
        User user = loginUserSupport.requireLogin(httpRequest);

        ExpertApplication application = authService.findLatestExpertApplication(user.getId());

        return ApiResponse.ok(application);
    }

    /** 获取当前登录用户审核通过后的专家资料。 */
    @GetMapping("/expert-profile/me")
    public ApiResponse<ExpertProfile> getMyExpertProfile(
            HttpServletRequest request) {

        // 先确认请求来自有效的登录用户。
        User user = loginUserSupport.requireLogin(request);

        // 申请过不代表已经成为专家，必须再次检查 EXPERT 角色。
        authService.requireRole(user.getId(), "EXPERT");

        // 查询审核通过后的当前专家资料。
        ExpertProfile profile = authService.findMyExpertProfile(user.getId());

        return ApiResponse.ok(profile);
    }
}
