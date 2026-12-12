package cn.edu.bjfu.senzhi.modules.identity.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.security.LoginUserSupport;
import cn.edu.bjfu.senzhi.common.security.RequireRole;
import cn.edu.bjfu.senzhi.modules.identity.dto.ExpertApplicationReviewRequest;
import cn.edu.bjfu.senzhi.modules.identity.entity.ExpertApplication;
import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 管理员审核专家认证申请的 JSON 接口。 */
@RestController
@RequireRole({"SYSTEM_ADMIN", "SUPER_ADMIN"})
@RequestMapping("/api/identity/admin/expert-applications")
public class ExpertApplicationAdminController {

    private final AuthService authService;
    private final LoginUserSupport loginUserSupport;

    public ExpertApplicationAdminController(
            AuthService authService,
            LoginUserSupport loginUserSupport) {
        this.authService = authService;
        this.loginUserSupport = loginUserSupport;
    }

    /** 查询待审核申请；只有系统管理员或超级管理员可以访问。 */
    @GetMapping("/pending")
    public ApiResponse<List<ExpertApplication>> findPending(HttpServletRequest request) {
        User reviewer = loginUserSupport.requireLogin(request);
        return ApiResponse.ok(authService.findPendingExpertApplications(reviewer.getId()));
    }

    /** 审核申请。审核人 ID 从登录 Session 对应的用户取得。 */
    @PostMapping("/{applicationId}/review")
    public ApiResponse<ExpertApplication> review(
            @PathVariable Long applicationId,
            @Valid @RequestBody ExpertApplicationReviewRequest reviewRequest,
            HttpServletRequest request) {
        User reviewer = loginUserSupport.requireLogin(request);
        ExpertApplication application = authService.reviewExpertApplication(
                applicationId,
                reviewer.getId(),
                reviewRequest);
        return ApiResponse.ok(application);
    }
}
