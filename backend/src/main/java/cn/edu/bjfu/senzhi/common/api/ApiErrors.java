package cn.edu.bjfu.senzhi.common.api;


import cn.edu.bjfu.senzhi.common.audit.OperationAuditService;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.context.request.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@org.springframework.core.annotation.Order(10)
@RestControllerAdvice(basePackages={"cn.edu.bjfu.senzhi.modules.fieldwork", "cn.edu.bjfu.senzhi.modules.identity", "cn.edu.bjfu.senzhi.modules.execution", "cn.edu.bjfu.senzhi.modules.community", "cn.edu.bjfu.senzhi.modules.recognition", "cn.edu.bjfu.senzhi.modules.knowledge", "cn.edu.bjfu.senzhi.modules.admin"})
public class ApiErrors {
    private static final Logger LOG=LoggerFactory.getLogger(ApiErrors.class);
    private final ObjectProvider<OperationAuditService> audit;
    public ApiErrors(ObjectProvider<OperationAuditService> audit){this.audit=audit;}
    @ExceptionHandler(ApiException.class) public ResponseEntity<?> business(ApiException ex){return response(ex.status,ex.getMessage());}
    @ExceptionHandler(PlanDraftException.class) public ResponseEntity<?> plan(PlanDraftException ex){return response(ex.getStatus().value(),ex.getMessage());}
    @ExceptionHandler(DataIntegrityViolationException.class) public ResponseEntity<?> integrity(DataIntegrityViolationException ex){return response(409,"记录重复、关联不存在或字段违反数据库约束，请检查后重试");}
    @ExceptionHandler(org.springframework.dao.ConcurrencyFailureException.class) public ResponseEntity<?> concurrency(Exception ex){return response(409,"数据正在被其他操作修改，请刷新重试");}
    @ExceptionHandler({org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class}) public ResponseEntity<?> input(Exception ex){return response(400,"请求格式或参数类型错误");}
    // 避免本地统一登录检查抛出的 401/403 被兜底异常处理改成 500。
    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<?> status(org.springframework.web.server.ResponseStatusException ex){return response(ex.getStatusCode().value(),ex.getReason());}
    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    public ResponseEntity<?> validation(org.springframework.web.bind.MethodArgumentNotValidException ex){var error=ex.getBindingResult().getFieldError();return response(400,error==null?"请求参数不正确":error.getDefaultMessage());}
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> illegalArgument(IllegalArgumentException ex){return response(400,ex.getMessage());}
    @ExceptionHandler(Exception.class) public ResponseEntity<?> unexpected(Exception ex){LOG.error("Fieldwork operation failed",ex);return response(500,"操作失败，请稍后重试");}
    ResponseEntity<?> response(int status,String message){
        try{var writer=audit.getIfAvailable();var attributes=RequestContextHolder.getRequestAttributes();if(writer!=null&&attributes instanceof ServletRequestAttributes current)writer.failure(current.getRequest(),status);}catch(Exception ex){LOG.warn("Unable to persist failed-operation audit",ex);}
        Map<String,Object> result=new LinkedHashMap<>();result.put("code",switch(status){case 400->"BAD_REQUEST";case 401->"UNAUTHORIZED";case 403->"FORBIDDEN";case 404->"NOT_FOUND";case 409->"CONFLICT";case 429->"TOO_MANY_REQUESTS";default->"INTERNAL_ERROR";});result.put("message",message);result.put("data",null);return ResponseEntity.status(status).body(result);
    }
}
