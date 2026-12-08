package cn.edu.bjfu.senzhi.teaching.aop;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记需要 AOP 统计的教学示例方法。
 *
 * <p>@Target(METHOD) 表示只能标在方法上；@Retention(RUNTIME) 表示运行时仍保留，
 * 这样 Spring AOP 才能通过反射读取注解。value 是展示在统计日志里的名称。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface TeachingAudited {
    String value() default "";
}
