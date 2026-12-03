package cn.edu.bjfu.senzhi.modules.identity.controller;
import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.common.audit.OperationAuditService;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/identity")
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class SessionController {
    private final SessionIdentity identity;private final OperationAuditService audit;
    public SessionController(SessionIdentity identity,OperationAuditService audit){this.identity=identity;this.audit=audit;}
    @PostMapping("/session") public Object login(@RequestBody Map<String,String> body,HttpServletRequest request){var info=identity.login(body.get("username"),body.get("password"),request);var p=identity.current(request.getSession(false));audit.success(p.id(),p.role(),"LOGIN","SYS_USER",p.id(),Map.of());return ApiResponse.ok(info);}
    @GetMapping({"/session","/me"}) public Object me(HttpServletRequest request){return ApiResponse.ok(identity.info(request.getSession(false)));}
    @DeleteMapping("/session") public Object logout(HttpServletRequest request){var p=identity.current(request.getSession(false));identity.logout(request);audit.success(p.id(),p.role(),"LOGOUT","SYS_USER",p.id(),Map.of());return ApiResponse.ok(null);}
}
