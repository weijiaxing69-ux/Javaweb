package cn.edu.bjfu.senzhi.modules.identity.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.security.IdentitySessionSupport;
import cn.edu.bjfu.senzhi.common.security.LoginUserSupport;
import cn.edu.bjfu.senzhi.modules.identity.dto.LoginRequest;
import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

/** 兼容成员5已使用的身份地址；与原 /auth 接口共用密码验证和 Session。 */
@RestController
@RequestMapping("/api/identity")
public class IdentitySessionController {
    private final AuthService authService;
    private final LoginUserSupport loginUserSupport;
    private final IdentitySessionSupport sessions;

    public IdentitySessionController(AuthService authService,
            LoginUserSupport loginUserSupport, IdentitySessionSupport sessions) {
        this.authService = authService;
        this.loginUserSupport = loginUserSupport;
        this.sessions = sessions;
    }

    @PostMapping("/session")
    public ApiResponse<Map<String, Object>> login(
            @Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        User user = authService.login(body);
        sessions.establish(request, user);
        return ApiResponse.ok(info(user, request));
    }

    @GetMapping({"/session", "/me"})
    public ApiResponse<Map<String, Object>> me(HttpServletRequest request) {
        return ApiResponse.ok(info(loginUserSupport.requireLogin(request), request));
    }

    @DeleteMapping("/session")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        loginUserSupport.requireLogin(request);
        sessions.requireCsrf(request);
        request.getSession(false).invalidate();
        return ApiResponse.ok(null);
    }

    private Map<String, Object> info(User user, HttpServletRequest request) {
        List<String> roles = authService.findRoleCodes(user.getId());
        Map<String, Object> info = new LinkedHashMap<>();
        // 成员5使用字符串 ID、name/roles；原身份页面使用 displayName/roleCodes。
        info.put("id", user.getId().toString());
        info.put("username", user.getUsername());
        info.put("name", user.getDisplayName());
        info.put("displayName", user.getDisplayName());
        info.put("email", user.getEmail());
        info.put("roles", roles);
        info.put("roleCodes", roles);
        info.put("admin", roles.contains("SYSTEM_ADMIN") || roles.contains("SUPER_ADMIN"));
        info.put("csrfToken", request.getSession(false).getAttribute("csrfToken"));
        return info;
    }
}
