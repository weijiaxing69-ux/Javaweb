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

/** AOP 环绕通知：记录教学方法的执行结果和耗时，不记录参数内容。 */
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
            long cost = (System.nanoTime() - started) / 1_000_000;
            String label = audited.value().isBlank()
                    ? joinPoint.getSignature().toShortString()
                    : audited.value();
            String line = label + "，" + (success ? "成功" : "失败") + "，" + cost + " ms";
            log.info("teaching AOP: {}", line);
            record(line, success);
        }
    }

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

    private boolean failedResponse() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletRequest) {
            var response = servletRequest.getResponse();
            return response != null && response.getStatus() >= 400;
        }
        return false;
    }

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
