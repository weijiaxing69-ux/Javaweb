package cn.edu.bjfu.senzhi.common.api;


import cn.edu.bjfu.senzhi.common.audit.OperationAuditService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.context.request.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 全局异常处理器。
 *
 * <p>@RestControllerAdvice 会拦截 modules 包下 Controller 抛出的异常，
 * 把不同异常映射成统一的 HTTP 状态码和 { code, message, data } 响应。
 * 同时把失败请求写入操作日志，便于追踪越权、参数错误等问题。</p>
 */
@RestControllerAdvice(basePackages="cn.edu.bjfu.senzhi.modules")
public class ApiErrors {
    private static final Logger LOG=LoggerFactory.getLogger(ApiErrors.class);
    private final ObjectProvider<OperationAuditService> audit;
    public ApiErrors(ObjectProvider<OperationAuditService> audit){this.audit=audit;}

    /** Service 主动抛出的业务异常，状态码和消息都按原样返回。 */
    @ExceptionHandler(ApiException.class) public ResponseEntity<?> business(ApiException ex)
        {return response(ex.status,ex.getMessage());}
    /** 数据库唯一键、外键、非空约束等错误统一视为 409，不把底层 SQL 暴露给前端。 */
    @ExceptionHandler(DataIntegrityViolationException.class) public ResponseEntity<?> integrity(DataIntegrityViolationException ex)
        {return response(409,"记录重复、关联不存在或字段违反数据库约束，请检查后重试");}
    /** 并发修改冲突，例如乐观锁版本号不一致。 */
    @ExceptionHandler(org.springframework.dao.ConcurrencyFailureException.class) public ResponseEntity<?> concurrency(Exception ex)
        {return response(409,"数据正在被其他操作修改，请刷新重试");}
    /** JSON 解析失败或参数类型不匹配，统一返回 400。 */
    @ExceptionHandler({org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class}) public ResponseEntity<?> input(Exception ex){return response(400,"请求格式或参数类型错误");}
    /** 兜底异常：记录服务器日志，但只向前端返回通用提示，避免泄露堆栈。 */
    @ExceptionHandler(Exception.class) public ResponseEntity<?> unexpected(Exception ex)
        {LOG.error("Request failed",ex);return response(500,"操作失败，请稍后重试");}

    /** 构造统一错误响应，并尝试把失败动作写入审计日志（审计失败不能影响主响应）。 */
    ResponseEntity<?> response(int status,String message){
        try{
            var writer=audit.getIfAvailable();
            var attributes=RequestContextHolder.getRequestAttributes();
            if(writer!=null&&attributes instanceof ServletRequestAttributes current)writer.failure(current.getRequest(),status);
        }catch(Exception ex){
            // 审计只是旁路记录，写日志失败时仍要返回原始错误响应。
            LOG.warn("Unable to persist failed-operation audit",ex);
        }
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("code",switch(status){
            case 400->"BAD_REQUEST";
            case 401->"UNAUTHENTICATED";
            case 403->"FORBIDDEN";
            case 404->"NOT_FOUND";
            case 409->"CONFLICT";
            case 429->"TOO_MANY_REQUESTS";
            default->"INTERNAL_ERROR";
        });
        result.put("message",message);
        result.put("data",null);
        return ResponseEntity.status(status).body(result);
    }
}
