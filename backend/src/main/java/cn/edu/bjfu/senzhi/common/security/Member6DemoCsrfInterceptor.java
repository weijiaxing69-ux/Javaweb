package cn.edu.bjfu.senzhi.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** 本地演示环境沿用成员4的 Session Cookie + CSRF 请求约定。 */
@Component
@Profile("local & member6-demo")
public class Member6DemoCsrfInterceptor implements HandlerInterceptor {
    private final ObjectMapper objectMapper;

    public Member6DemoCsrfInterceptor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        String method = request.getMethod();
        if ("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method)) return true;

        String path = request.getRequestURI().substring(request.getContextPath().length());
        // 建立会话本身不可能先有 CSRF Token；和正式登录接口一样作为例外。
        if ("POST".equals(method) && ("/api/execution/demo-session".equals(path)
                || "/api/identity/session".equals(path))) return true;

        HttpSession session = request.getSession(false);
        Object userId = session == null ? null : session.getAttribute("currentUserId");
        if (userId == null) return reject(response, 401, "UNAUTHENTICATED", "请先选择工作身份。");

        Object expected = session.getAttribute("csrfToken");
        String supplied = request.getHeader("X-CSRF-Token");
        if (!(expected instanceof String token) || supplied == null
                || !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8))) {
            return reject(response, 403, "CSRF_INVALID", "请求校验失败，请刷新身份选择状态。");
        }
        return true;
    }

    private boolean reject(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(), new ApiResponse<>(code, message, null));
        return false;
    }
}
