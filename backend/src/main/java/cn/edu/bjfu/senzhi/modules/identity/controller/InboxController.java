package cn.edu.bjfu.senzhi.modules.identity.controller;
import cn.edu.bjfu.senzhi.common.api.*;
import cn.edu.bjfu.senzhi.common.audit.PlatformEventMapper;
import cn.edu.bjfu.senzhi.common.notification.NotificationService;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/identity")
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class InboxController {
    private final SessionIdentity identity;private final NotificationService notifications;private final PlatformEventMapper events;
    public InboxController(SessionIdentity identity,NotificationService notifications,PlatformEventMapper events){this.identity=identity;this.notifications=notifications;this.events=events;}
    @GetMapping("/notifications") public Object list(@RequestParam(defaultValue="false") boolean unread,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,HttpServletRequest req){return ApiResponse.ok(notifications.list(identity.current(req.getSession(false)).id(),unread,page,pageSize));}
    @PostMapping("/notifications/{id}/read") public Object read(@PathVariable long id,HttpServletRequest req){identity.csrf(req);notifications.read(identity.current(req.getSession(false)).id(),id);return ApiResponse.ok(null);}
    @GetMapping("/operation-logs") public Object logs(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize,HttpServletRequest req){var p=identity.current(req.getSession(false));if(!p.admin())throw new ApiException(403,"仅系统管理员可查询操作日志");if(page<1||pageSize<1||pageSize>100)throw ApiException.bad("分页参数超出范围");long total=events.logCount();int valid=(int)Math.min(page,Math.max(1,(total+pageSize-1)/pageSize));return ApiResponse.ok(Map.of("items",events.logs(pageSize,(valid-1)*pageSize).stream().map(NotificationService::view).toList(),"total",total,"page",valid,"pageSize",pageSize));}
}
