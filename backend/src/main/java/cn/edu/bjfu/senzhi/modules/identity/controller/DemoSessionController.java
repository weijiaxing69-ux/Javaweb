package cn.edu.bjfu.senzhi.modules.identity.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.execution.mapper.DemoTaskMapper;
import cn.edu.bjfu.senzhi.modules.fieldwork.mapper.FieldworkMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 本地展示用的免密码身份选择。正式登录仍由统一身份模块负责。 */
@RestController
@Profile("local & member6-demo")
@RequestMapping("/api/execution/demo-session")
public class DemoSessionController {
    private static final Set<String> DEMO_IDENTITIES = Set.of(
            "member6-demo", "member6-sample-manager-b", "member6-sample-manager-c",
            "member6-sample-admin", "member6-field-worker", "member6-sample-worker-b",
            "member6-sample-worker-01", "member6-sample-worker-02",
            "member6-sample-worker-03", "member6-sample-worker-04");

    private final DemoTaskMapper taskMapper;
    private final FieldworkMapper fieldworkMapper;
    private final SecureRandom random = new SecureRandom();

    public DemoSessionController(DemoTaskMapper taskMapper, FieldworkMapper fieldworkMapper) {
        this.taskMapper = taskMapper;
        this.fieldworkMapper = fieldworkMapper;
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> chooseIdentity(@RequestBody Map<String, String> body,
                                                           HttpServletRequest request) {
        String identity = body.get("identity");
        String role = body.get("role");
        if (identity == null || !DEMO_IDENTITIES.contains(identity)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择演示列表中的身份。");
        }
        if (role == null || !Set.of("ORG_MANAGER", "FIELD_WORKER", "SYSTEM_ADMIN").contains(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "工作角色无效。");
        }

        Long userId = taskMapper.selectUserIdForRole(identity, role);
        Map<String, Object> user = fieldworkMapper.selectActor(identity);
        if (userId == null || user == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "该演示身份没有对应角色，请先执行演示数据脚本。");
        }

        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) oldSession.invalidate();
        HttpSession session = request.getSession(true);
        String csrfToken = newCsrfToken();
        session.setAttribute("currentUserId", String.valueOf(userId));
        session.setAttribute("authVersion", String.valueOf(user.get("authVersion")));
        session.setAttribute("csrfToken", csrfToken);
        session.setAttribute("member6WorkflowRole", role);
        session.setAttribute("member6WorkflowIdentity", identity);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(userId));
        result.put("name", user.get("displayName"));
        result.put("roles", List.of(role));
        result.put("role", role);
        result.put("identity", identity);
        result.put("admin", "SYSTEM_ADMIN".equals(role));
        result.put("csrfToken", csrfToken);
        return ApiResponse.ok(result);
    }

    @DeleteMapping
    public ApiResponse<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        return ApiResponse.ok(null);
    }

    private String newCsrfToken() {
        byte[] token = new byte[32];
        random.nextBytes(token);
        return HexFormat.of().formatHex(token);
    }
}
