package cn.edu.bjfu.senzhi.modules.recognition.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class SessionCurrentUserProviderTest {

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void readsCurrentUserFromSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession().setAttribute(SessionCurrentUserProvider.USER_ID, 42L);
        request.getSession().setAttribute(SessionCurrentUserProvider.ORGANIZATION_ID, 7L);
        request.getSession().setAttribute(SessionCurrentUserProvider.ROLES, List.of("REGISTERED_USER", "EXPERT"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        CurrentUser user = new SessionCurrentUserProvider().currentUser();

        assertThat(user.userId()).isEqualTo(42L);
        assertThat(user.organizationId()).isEqualTo(7L);
        assertThat(user.roles()).containsExactlyInAnyOrder("REGISTERED_USER", "EXPERT");
    }

    @Test
    void rejectsRequestWithoutAuthenticatedUser() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThatThrownBy(() -> new SessionCurrentUserProvider().currentUser())
                .isInstanceOf(ApiException.class)
                .satisfies(error -> {
                    ApiException exception = (ApiException) error;
                    assertThat(exception.getStatus().value()).isEqualTo(401);
                    assertThat(exception.getCode()).isEqualTo("UNAUTHORIZED");
                });
    }

    @Test
    void returnsEmptyOptionalWhenRequestHasNoSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(new SessionCurrentUserProvider().optionalCurrentUser()).isEmpty();
    }
}
