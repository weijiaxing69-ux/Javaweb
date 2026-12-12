package cn.edu.bjfu.senzhi.common.security;

import cn.edu.bjfu.senzhi.common.exception.GlobalExceptionHandler;
import cn.edu.bjfu.senzhi.modules.identity.controller.AuthController;
import cn.edu.bjfu.senzhi.modules.identity.controller.IdentitySessionController;
import cn.edu.bjfu.senzhi.modules.identity.controller.ExpertApplicationAdminController;
import cn.edu.bjfu.senzhi.modules.identity.dto.LoginRequest;
import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.identity.service.AuthService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 验证登录入口之间的 Session/响应契约；使用模拟业务层，不修改实际数据库。 */
class IdentityBranchCompatibilityTest {
    private AuthService auth;
    private MockMvc mvc;
    private User user;

    @BeforeEach
    void setup() {
        auth = mock(AuthService.class);
        user = new User();
        user.setId(12L);
        user.setUsername("testuser");
        user.setDisplayName("测试用户");
        user.setStatus("ACTIVE");
        user.setAuthVersion(0);
        when(auth.login(any(LoginRequest.class))).thenReturn(user);
        when(auth.findById(12L)).thenReturn(user);
        when(auth.findRoleCodes(12L)).thenReturn(List.of("REGISTERED_USER"));
        IdentitySessionSupport sessions = new IdentitySessionSupport(auth);
        LoginUserSupport users = new LoginUserSupport(auth, sessions);
        mvc = MockMvcBuilders.standaloneSetup(
                new AuthController(auth, users, sessions),
                new IdentitySessionController(auth, users, sessions),
                new ExpertApplicationAdminController(auth, users))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new RoleAuthorizationInterceptor(users, auth))
                .build();
    }

    private MockHttpSession loginAt(String path) throws Exception {
        MvcResult result = mvc.perform(post(path).contentType("application/json")
                .content("{\"username\":\"testuser\",\"password\":\"TestPass123\"}"))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void oldLoginWritesAllBranchKeysAndCanReadNewMe() throws Exception {
        MockHttpSession session = loginAt("/api/identity/auth/login");
        assertEquals(12L, session.getAttribute("LOGIN_USER_ID"));
        assertEquals(12L, session.getAttribute("senzhi.auth.userId"));
        assertEquals("12", session.getAttribute("currentUserId"));
        assertEquals("0", session.getAttribute("authVersion"));
        assertEquals(List.of("REGISTERED_USER"), session.getAttribute("senzhi.auth.roles"));
        assertNull(session.getAttribute("senzhi.auth.organizationId"));
        mvc.perform(get("/api/identity/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("REGISTERED_USER"))
                .andExpect(jsonPath("$.data.roleCodes[0]").value("REGISTERED_USER"))
                .andExpect(jsonPath("$.data.name").value("测试用户"))
                .andExpect(jsonPath("$.data.csrfToken").isString())
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
    }

    @Test
    void newLoginWorksWithOldMeAndLogoutChecksCsrf() throws Exception {
        MockHttpSession session = loginAt("/api/identity/session");
        mvc.perform(get("/api/identity/auth/me").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(12));
        mvc.perform(delete("/api/identity/session").session(session))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(delete("/api/identity/session").session(session)
                .header("X-CSRF-Token", session.getAttribute("csrfToken")))
                .andExpect(status().isOk());
        assertTrue(session.isInvalid());
    }

    @Test
    void loginRotatesSessionAndAuthorizationVersionInvalidatesIt() throws Exception {
        MockHttpSession old = new MockHttpSession();
        mvc.perform(post("/api/identity/session").session(old).contentType("application/json")
                .content("{\"username\":\"testuser\",\"password\":\"TestPass123\"}"))
                .andExpect(status().isOk());
        assertTrue(old.isInvalid());
        MockHttpSession current = loginAt("/api/identity/session");
        user.setAuthVersion(1);
        mvc.perform(get("/api/identity/me").session(current))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        assertTrue(current.isInvalid());
    }

    @Test
    void roleInterceptorRejectsAnonymousAndOrdinaryUser() throws Exception {
        String path = "/api/identity/admin/expert-applications/pending";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).session(loginAt("/api/identity/session")))
                .andExpect(status().isForbidden());
        verify(auth, never()).findPendingExpertApplications(anyLong());
    }

    @Test
    void administratorPassesAndRoleSnapshotRefreshesFromDatabase() throws Exception {
        MockHttpSession session = loginAt("/api/identity/session");
        when(auth.findRoleCodes(12L)).thenReturn(List.of("SUPER_ADMIN"));
        when(auth.hasRole(12L, "SUPER_ADMIN")).thenReturn(true);
        when(auth.findPendingExpertApplications(12L)).thenReturn(List.of());
        mvc.perform(get("/api/identity/admin/expert-applications/pending").session(session))
                .andExpect(status().isOk());
        assertEquals(List.of("SUPER_ADMIN"), session.getAttribute("senzhi.auth.roles"));
    }
}
