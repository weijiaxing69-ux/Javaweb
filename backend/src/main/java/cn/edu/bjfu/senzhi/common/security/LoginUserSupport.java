package cn.edu.bjfu.senzhi.common.security;

import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * 为 JSON 接口提供统一的登录检查。
 */
@Component
public class LoginUserSupport {

    private final AuthService authService;
    private final IdentitySessionSupport identitySessionSupport;

    public LoginUserSupport(AuthService authService, IdentitySessionSupport identitySessionSupport) {
        this.authService = authService;
        this.identitySessionSupport = identitySessionSupport;
    }

    /**
     * 获取当前登录用户。
     * 未登录、用户已删除或账号不可用时，返回 HTTP 401。
     */
    public User requireLogin(HttpServletRequest request) {

        // 读取已有 Session，不为未登录用户创建会话
        HttpSession session = request.getSession(false);
        // 判断这个会话是不是存在
        if (session == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "请先登录");
        }

        // 读取登录成功后保存的用户 ID
        Long userId = (Long) session.getAttribute("LOGIN_USER_ID");
        // 判断UserId是不是存在
        if (userId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "请先登录");
        }

        // 重新查询数据库，防止账号禁用后继续使用旧会话
        User user = authService.findById(userId);
        // 判断用户的状态
        if (user == null || !"ACTIVE".equals(user.getStatus())
                || !String.valueOf(user.getAuthVersion()).equals(session.getAttribute("authVersion"))) {
            session.invalidate();

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "登录状态已失效，请重新登录");
        }

        // 每次检查后刷新角色快照，供成员3读取。正式业务仍需再次校验数据范围。
        identitySessionSupport.refreshRoles(session, user);
        return user;
    }
}
