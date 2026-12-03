package cn.edu.bjfu.senzhi.modules.fieldwork.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.*;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fieldwork")
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class FieldworkController {
    @GetMapping("/status") public Object status(){return ApiResponse.ok(data.readiness());}
    private final FieldworkService data;private final FieldworkIdentity identity;private final TaskService tasks;private final AssignmentService assignments;
    public FieldworkController(FieldworkService data,FieldworkIdentity identity,TaskService tasks,AssignmentService assignments){this.data=data;this.identity=identity;this.tasks=tasks;this.assignments=assignments;}
    @PostMapping("/session") public Object login(@RequestBody Map<String,String> body,HttpServletRequest req){
        String origin=req.getHeader("Origin");
        if(origin!=null&&!origin.matches("https?://(localhost|127\\.0\\.0\\.1)(:[0-9]+)?")&&!origin.equals(req.getScheme()+"://"+req.getHeader("Host")))throw new FieldworkException(403,"不允许此来源登录");
        return ApiResponse.ok(identity.login(body.get("username"),body.get("password"),req));
    }
    @GetMapping("/session") public Object me(HttpServletRequest req){return ApiResponse.ok(identity.info(req.getSession(false)));}
    @DeleteMapping("/session") public Object logout(HttpServletRequest req){identity.csrf(req);req.getSession(false).invalidate();return ApiResponse.ok(null);}
    @GetMapping("/lookups/users") public Object users(@RequestParam(defaultValue="") String keyword,HttpServletRequest req){return ApiResponse.ok(data.users(identity.current(req.getSession(false)),keyword));}
    @GetMapping("/{resource}") public Object list(@PathVariable String resource,@RequestParam Map<String,String> query,HttpServletRequest req){return ApiResponse.ok(data.list(identity.current(req.getSession(false)),resource,query));}
    @GetMapping("/{resource}/{id:[0-9]+}") public Object detail(@PathVariable String resource,@PathVariable long id,HttpServletRequest req){return ApiResponse.ok(data.detail(identity.current(req.getSession(false)),resource,id));}
    @PostMapping("/{resource}") public Object create(@PathVariable String resource,@RequestBody Map<String,Object> body,HttpServletRequest req){identity.csrf(req);return ApiResponse.ok(data.save(identity.current(req.getSession(false)),resource,null,body));}
    @PatchMapping("/{resource}/{id:[0-9]+}") public Object update(@PathVariable String resource,@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletRequest req){identity.csrf(req);return ApiResponse.ok(data.save(identity.current(req.getSession(false)),resource,id,body));}
    @DeleteMapping("/{resource}/{id:[0-9]+}") public Object delete(@PathVariable String resource,@PathVariable long id,HttpServletRequest req){identity.csrf(req);data.delete(identity.current(req.getSession(false)),resource,id);return ApiResponse.ok(null);}
    public record Batch(List<String> ids) {}
    @PostMapping("/{resource}/batch-delete") public Object batch(@PathVariable String resource,@RequestBody Batch body,HttpServletRequest req){identity.csrf(req);return ApiResponse.ok(data.batchDelete(identity.current(req.getSession(false)),resource,body.ids()));}
    @GetMapping("/organizations/{organizationId}/members") public Object members(@PathVariable long organizationId,@RequestParam Map<String,String> query,HttpServletRequest req){query.put("organizationId",String.valueOf(organizationId));return ApiResponse.ok(data.list(identity.current(req.getSession(false)),"members",query));}
    @PostMapping("/organizations/{organizationId}/members") public Object member(@PathVariable long organizationId,@RequestBody Map<String,Object> body,HttpServletRequest req){identity.csrf(req);body.put("organizationId",String.valueOf(organizationId));return ApiResponse.ok(data.save(identity.current(req.getSession(false)),"members",null,body));}
    @PatchMapping("/work-areas/{id}/boundary") public Object boundary(@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletRequest req){identity.csrf(req);if(!Set.of("boundary","boundaryVersion").containsAll(body.keySet()))throw FieldworkException.bad("边界接口仅接收boundary及boundaryVersion");return ApiResponse.ok(data.save(identity.current(req.getSession(false)),"work-areas",id,body));}
    @GetMapping("/tasks/{id}/planning-context") public Object context(@PathVariable long id,HttpServletRequest req){return ApiResponse.ok(tasks.getPlanningContext(identity.current(req.getSession(false)),id));}
    public record Assign(List<String> userIds,String reason) {}
    @PostMapping("/tasks/{id}/assign") public Object assign(@PathVariable long id,@RequestBody Assign body,HttpServletRequest req){identity.csrf(req);assignments.assign(identity.current(req.getSession(false)),id,body.userIds(),body.reason());return ApiResponse.ok(null);}
    public record Reason(String reason) {}
    @PostMapping("/tasks/{id}/cancel") public Object cancel(@PathVariable long id,@RequestBody Reason body,HttpServletRequest req){identity.csrf(req);tasks.cancel(identity.current(req.getSession(false)),id,body.reason());return ApiResponse.ok(null);}
    @PostMapping("/tasks/{id}/reopen") public Object reopen(@PathVariable long id,@RequestBody Reason body,HttpServletRequest req){identity.csrf(req);tasks.reopen(identity.current(req.getSession(false)),id,body.reason());return ApiResponse.ok(null);}
}
