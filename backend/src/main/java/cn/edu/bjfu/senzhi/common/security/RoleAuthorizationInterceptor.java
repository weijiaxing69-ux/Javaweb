package cn.edu.bjfu.senzhi.common.security;

import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;

//用来检查角色权限
@Component
public class RoleAuthorizationInterceptor implements HandlerInterceptor {
    private final LoginUserSupport loginUserSupport;
    private final AuthService authService;

    // TODO 在这里完成初始化的代码
    public RoleAuthorizationInterceptor(
            LoginUserSupport loginUserSupport,
            AuthService authService) {
        this.loginUserSupport = loginUserSupport;
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {

        // 如果不是controller
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }

        // 优先读取方法上的角色要求；没有时读取 Controller 类上的要求
        RequireRole requirement = method.getMethodAnnotation(RequireRole.class);
        if (requirement == null) {
            requirement = method.getBeanType().getAnnotation(RequireRole.class);
        }

        // 没标注 @RequireRole 的接口，不进行角色拦截
        if (requirement == null) {
            return true;
        }

        // 先确认已经登录，并取得 Session 对应的用户
        User user = loginUserSupport.requireLogin(request);

        // 注解中列出的角色是“满足其中任意一个即可”
        boolean allowed = Arrays.stream(requirement.value())
                .anyMatch(roleCode -> authService.hasRole(user.getId(), roleCode));

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "没有访问该功能的权限");
        }

        return true;
    }
}
