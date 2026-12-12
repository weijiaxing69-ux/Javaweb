package cn.edu.bjfu.senzhi.modules.recognition.security;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import jakarta.servlet.http.HttpSession;
import java.util.LinkedHashSet;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
@ConditionalOnProperty(prefix = "senzhi.recognition", name = "enabled", havingValue = "true")
public class SessionCurrentUserProvider implements CurrentUserProvider {

    public static final String USER_ID = "LOGIN_USER_ID";
    public static final String ORGANIZATION_ID = "senzhi.auth.organizationId";
    public static final String ROLES = "senzhi.auth.roles";

    private final SessionAccountMapper accounts;

    public SessionCurrentUserProvider(SessionAccountMapper accounts) {
        this.accounts = accounts;
    }

    @Override
    public CurrentUser currentUser() {
        return optionalCurrentUser().orElseThrow(this::unauthorized);
    }

    @Override
    public Optional<CurrentUser> optionalCurrentUser() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return Optional.empty();
        }

        HttpSession session = servletAttributes.getRequest().getSession(false);
        if (session == null) {
            return Optional.empty();
        }

        Long userId = positiveLong(session.getAttribute(USER_ID));
        if (userId == null) {
            return Optional.empty();
        }

        // 与成员1一致：账号被禁用、删除或授权版本变更后，旧 Session 不再有效。
        var user = accounts.user(userId);
        if (user == null || !"ACTIVE".equals(user.get("status"))
                || !String.valueOf(user.get("auth_version")).equals(session.getAttribute("authVersion"))) {
            session.invalidate();
            return Optional.empty();
        }

        // 角色从数据库读取，不能只相信登录时缓存的角色列表。
        Long organizationId = positiveLong(session.getAttribute(ORGANIZATION_ID));
        if (organizationId != null && accounts.activeMembership(userId, organizationId) == 0) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "没有该单位的访问权限");
        }
        return Optional.of(new CurrentUser(userId, organizationId,
                new LinkedHashSet<>(accounts.roles(userId))));
    }

    private Long positiveLong(Object value) {
        if (value instanceof Number number && number.longValue() > 0) {
            return number.longValue();
        }
        return null;
    }

    private ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录后再操作");
    }
}
