package cn.edu.bjfu.senzhi.modules.identity.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.security.LoginUserSupport;
import cn.edu.bjfu.senzhi.common.security.RequireRole;
import cn.edu.bjfu.senzhi.modules.identity.dto.GrantRoleRequest;
import cn.edu.bjfu.senzhi.modules.identity.dto.UpdateUserStatusRequest;
import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 系统管理员账号状态和角色管理接口。 */
@RestController
@RequireRole({"SYSTEM_ADMIN", "SUPER_ADMIN"})
@RequestMapping("/api/identity/admin/users")
public class AdminUserController {

    private final AuthService authService;
    private final LoginUserSupport loginUserSupport;

    public AdminUserController(
            AuthService authService,
            LoginUserSupport loginUserSupport) {
        this.authService = authService;
        this.loginUserSupport = loginUserSupport;
    }

    /** 查询账号管理列表。 */
    @GetMapping
    public ApiResponse<java.util.List<cn.edu.bjfu.senzhi.modules.identity.vo.AdminUserVO>> listUsers(
            HttpServletRequest request) {
        User operator = loginUserSupport.requireLogin(request);
        return ApiResponse.ok(
                authService.findUsersForAdministration(operator.getId()));
    }

    /** 启用或禁用指定账号；操作人身份从当前 Session 获取。 */
    @PatchMapping("/{userId}/status")
    public ApiResponse<Void> updateStatus(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateUserStatusRequest statusRequest,
            HttpServletRequest request) {
        User operator = loginUserSupport.requireLogin(request);
        authService.updateUserStatus(
                operator.getId(), userId, statusRequest.status());
        return ApiResponse.ok(null);
    }

    /** 授予指定角色；授权人 ID 由后端从登录身份确定。 */
    @PutMapping("/{userId}/roles")
    public ApiResponse<Void> grantRole(
            @PathVariable Long userId,
            @Valid @RequestBody GrantRoleRequest roleRequest,
            HttpServletRequest request) {
        User operator = loginUserSupport.requireLogin(request);
        authService.grantRole(
                operator.getId(), userId, roleRequest.roleCode());
        return ApiResponse.ok(null);
    }

    /** 撤销指定角色。 */
    @DeleteMapping("/{userId}/roles/{roleCode}")
    public ApiResponse<Void> revokeRole(
            @PathVariable Long userId,
            @PathVariable String roleCode,
            HttpServletRequest request) {
        User operator = loginUserSupport.requireLogin(request);
        authService.revokeRole(operator.getId(), userId, roleCode);
        return ApiResponse.ok(null);
    }
}
