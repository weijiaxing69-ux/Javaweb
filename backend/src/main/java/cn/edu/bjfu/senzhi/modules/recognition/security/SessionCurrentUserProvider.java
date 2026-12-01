package cn.edu.bjfu.senzhi.modules.recognition.security;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import jakarta.servlet.http.HttpSession;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
public class SessionCurrentUserProvider implements CurrentUserProvider {

    public static final String USER_ID = "senzhi.auth.userId";
    public static final String ORGANIZATION_ID = "senzhi.auth.organizationId";
    public static final String ROLES = "senzhi.auth.roles";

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

        return Optional.of(new CurrentUser(
                userId,
                positiveLong(session.getAttribute(ORGANIZATION_ID)),
                stringSet(session.getAttribute(ROLES))));
    }

    private Long positiveLong(Object value) {
        if (value instanceof Number number && number.longValue() > 0) {
            return number.longValue();
        }
        return null;
    }

    private Set<String> stringSet(Object value) {
        if (value instanceof Collection<?> collection) {
            LinkedHashSet<String> roles = new LinkedHashSet<>();
            collection.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .filter(role -> !role.isBlank())
                    .forEach(roles::add);
            return roles;
        }
        if (value instanceof String text && !text.isBlank()) {
            return Set.of(text.split("\\s*,\\s*"));
        }
        return Set.of();
    }

    private ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录后再操作");
    }
}
