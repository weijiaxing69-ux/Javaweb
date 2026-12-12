package cn.edu.bjfu.senzhi.common.security;

import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * 统一管理登录成功后的 HttpSession。
 *
 * <p>
 * Session 只保存当前登录用户的标识和经过后端确认的安全信息，
 * 不接受前端传入的 userId、角色或组织范围。后续请求仍需要重新查询数据库，
 * 因此 Session 中的值不能作为永久权限凭证。
 * </p>
 */
@Component
public class IdentitySessionSupport {
    /** 用于从数据库查询用户角色。 */
    private final AuthService authService;

    /** Spring 通过构造方法注入认证服务。 */
    public IdentitySessionSupport(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 登录成功后创建新的 Session，并写入项目约定的属性。
     *
     * @param request 当前登录请求
     * @param user    已经由 AuthService 验证过密码和账号状态的用户
     * @return 新创建的 Session
     */
    public HttpSession establish(HttpServletRequest request, User user) {
        // 登录成功后销毁旧 Session，避免沿用登录前的会话 ID，降低会话固定攻击风险。
        HttpSession old = request.getSession(false);
        if (old != null) {
            old.invalidate();
        }

        // true 表示：如果当前没有 Session，就创建一个新的 Session。
        HttpSession session = request.getSession(true);

        // 保存后端确认过的用户 ID，后续接口据此查询当前用户。
        session.setAttribute("LOGIN_USER_ID", user.getId());

        // 成员3按 Number 读取用户 ID，因此这里保存 Long，而不是字符串。
        session.setAttribute("senzhi.auth.userId", user.getId());

        // 为成员5保留字符串格式的兼容字段。
        session.setAttribute("currentUserId", user.getId().toString());

        // 登录时记录数据库中的授权版本；后续请求会拿它和数据库值比较。
        session.setAttribute("authVersion", String.valueOf(user.getAuthVersion()));

        // 角色快照只用于快速读取，真正的权限仍由后端再次检查。
        refreshRoles(session, user);

        // 生成不可预测的随机值，用于校验修改型请求的 CSRF 请求头。
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        session.setAttribute("csrfToken", HexFormat.of().formatHex(bytes));

        // 单位范围须由成员5根据 org_member 计算，不能从前端提交值直接写入。
        return session;
    }

    /**
     * 从数据库重新读取角色并更新 Session 中的角色快照。
     * 角色被授予或撤销后，后续登录检查可以刷新这个值。
     */
    public void refreshRoles(HttpSession session, User user) {
        List<String> roles = authService.findRoleCodes(user.getId());
        session.setAttribute("senzhi.auth.roles", List.copyOf(roles));
    }

    /**
     * 校验修改型请求携带的 CSRF Token。
     *
     * <p>
     * Token 必须同时存在于当前 Session 和请求头 X-CSRF-Token 中，
     * 否则拒绝请求。
     * </p>
     */
    public void requireCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object token = session == null ? null : session.getAttribute("csrfToken");
        if (token == null || !token.equals(request.getHeader("X-CSRF-Token"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "请求校验失败，请刷新登录状态");
        }
    }
}
