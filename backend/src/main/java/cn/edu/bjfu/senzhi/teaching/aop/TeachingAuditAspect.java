package cn.edu.bjfu.senzhi.teaching.aop;

import jakarta.servlet.ServletContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * AOP 环绕通知：记录教学方法的执行结果和耗时，不记录参数内容。
 *
 * <p>@Around("@annotation(audited)") 表示拦截所有标注了 @TeachingAudited 的方法。
 * joinPoint.proceed() 真正执行目标方法；环绕通知可以在执行前后做事，
 * 这里统计耗时、成功/失败，并把结果写入 application 作用域。</p>
 *
 * <p>判断失败的依据是响应状态码 >= 400，而不是异常：
 * 有些方法会正常返回错误视图，不会抛异常。</p>
 */
@Aspect
@Component
public class TeachingAuditAspect {
    private static final Logger log = LoggerFactory.getLogger(TeachingAuditAspect.class);
    private static final String STATS_ATTR = "teachingAuditStats";

    @Around("@annotation(audited)")
    public Object around(ProceedingJoinPoint joinPoint, TeachingAudited audited) throws Throwable {
        long started = System.nanoTime();
        boolean success = false;
        try {
            Object result = joinPoint.proceed();
            success = !failedResponse();
            return result;
        } finally {
            // 无论目标方法是否抛异常，finally 都会记录耗时。
            long cost = (System.nanoTime() - started) / 1_000_000;
            String label = audited.value().isBlank()
                    ? joinPoint.getSignature().toShortString()
                    : audited.value();
            String line = label + "，" + (success ? "成功" : "失败") + "，" + cost + " ms";
            log.info("teaching AOP: {}", line);
            record(line, success);
        }
    }

    /** 把统计写入 ServletContext；AOP 可能被非 Web 方法触发，因此先判断请求上下文。 */
    private void record(String line, boolean success) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletRequest) {
            TeachingAuditStats stats = stats(servletRequest.getRequest().getServletContext());
            if (success) {
                stats.success(line);
            } else {
                stats.failure(line);
            }
        }
    }

    /** 当前响应状态码 >= 400 时视为失败。 */
    private boolean failedResponse() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletRequest) {
            var response = servletRequest.getResponse();
            return response != null && response.getStatus() >= 400;
        }
        return false;
    }

    /** 获取 application 作用域中的统计对象，不存在时创建。 */
    private TeachingAuditStats stats(ServletContext context) {
        Object value = context.getAttribute(STATS_ATTR);
        if (value instanceof TeachingAuditStats stats) {
            return stats;
        }
        synchronized (context) {
            Object existing = context.getAttribute(STATS_ATTR);
            if (existing instanceof TeachingAuditStats stats) {
                return stats;
            }
            TeachingAuditStats created = new TeachingAuditStats();
            context.setAttribute(STATS_ATTR, created);
            return created;
        }
    }
}
