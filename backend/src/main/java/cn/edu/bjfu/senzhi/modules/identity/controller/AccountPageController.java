package cn.edu.bjfu.senzhi.modules.identity.controller;

import cn.edu.bjfu.senzhi.modules.identity.dto.LoginRequest;
import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.service.AuthService;
import cn.edu.bjfu.senzhi.common.security.IdentitySessionSupport;
import cn.edu.bjfu.senzhi.common.security.LoginUserSupport;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.servlet.http.HttpServletRequest;
import cn.edu.bjfu.senzhi.modules.identity.dto.ExpertApplicationRequest;
import jakarta.validation.Valid;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
// 下方页面开头都是 /account
@RequestMapping("/account")
public class AccountPageController {
    private final AuthService authService;
    private final IdentitySessionSupport identitySessionSupport;
    private final LoginUserSupport loginUserSupport;

    // TODO 定义初始化函数
    public AccountPageController(AuthService authService,
            IdentitySessionSupport identitySessionSupport, LoginUserSupport loginUserSupport) {
        this.authService = authService;
        this.identitySessionSupport = identitySessionSupport;
        this.loginUserSupport = loginUserSupport;
    }

    @GetMapping("/login") // 其实得到的是 jsp/identity/login.jsp
    public String loginPage() {
        return "identity/login";
    }

    @PostMapping("/login")
    public String login(
            @RequestParam("username") String username,
            @RequestParam("password") String password,
            HttpServletRequest httpRequest,
            Model model) {

        if (!StringUtils.hasText(username)
                || !StringUtils.hasText(password)) {
            model.addAttribute("error", "账号和密码不能为空");
            return "identity/login";
        }

        LoginRequest request = new LoginRequest();
        request.setUsername(username.trim());
        request.setPassword(password);

        try {
            User user = authService.login(request);
            identitySessionSupport.establish(httpRequest, user);
            return "redirect:/account/profile";
        } catch (IllegalArgumentException exception) {
            model.addAttribute("error", "账号或密码错误");
            model.addAttribute("username", username);
            return "identity/login";
        }
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return "redirect:/account/login";
    }

    // JSP 表单和 JSON 接口共用 Service；用户身份始终从 Servlet Session 读取。
    @GetMapping("/expert-application")
    public String expertApplication(HttpServletRequest request, Model model) {
        Long userId = activeUserId(request);
        if (userId == null) {
            return "redirect:/account/login";
        }
        model.addAttribute("application", authService.findLatestExpertApplication(userId));
        return "identity/expert-application";
    }

    @PostMapping("/expert-application")
    public String submitExpertApplication(
            @Valid @ModelAttribute("form") ExpertApplicationRequest form,
            BindingResult errors,
            HttpServletRequest request,
            Model model) {
        Long userId = activeUserId(request);
        if (userId == null) {
            return "redirect:/account/login";
        }
        if (errors.hasErrors()) {
            model.addAttribute("error", errors.getAllErrors().get(0).getDefaultMessage());
        } else {
            try {
                authService.submitExpertApplication(userId, form);
                // 重定向后刷新页面不会重复提交表单。
                return "redirect:/account/expert-application";
            } catch (IllegalArgumentException exception) {
                model.addAttribute("error", exception.getMessage());
            }
        }
        model.addAttribute("application", authService.findLatestExpertApplication(userId));
        return "identity/expert-application";
    }

    // 每次访问重新检查账号状态，避免禁用账号继续使用旧会话。
    private Long activeUserId(HttpServletRequest request) {
        try {
            return loginUserSupport.requireLogin(request).getId();
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode().value() != 401) {
                throw exception;
            }
            return null;
        }
    }

    @GetMapping("/profile")
    public String profile(HttpServletRequest request, Model model) {
        Long userId = activeUserId(request);
        if (userId == null) {
            return "redirect:/account/login";
        }
        User user = authService.findById(userId);
        // 判断用户是否存在以及用户是否被禁用
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            request.getSession(false).invalidate();
            // 重新回到登录页面
            return "redirect:/account/login";
        }

        model.addAttribute("user", user);
        // 查询用户拥有的角色编码 并且交给JSP
        model.addAttribute("roleCodes", authService.findRoleCodes(userId));

        // 返回页面
        return "identity/profile";
    }
}
