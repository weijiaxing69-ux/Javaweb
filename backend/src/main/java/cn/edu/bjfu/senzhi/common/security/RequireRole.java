package cn.edu.bjfu.senzhi.common.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记一个需要指定角色才能访问的 Controller 方法或类。
 */

// 这个是我自定义的注解 通过反射进行读取
@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    /**
     * 允许访问的角色编码。
     * 如果标记多个角色，用户拥有其中任意一个就允许访问。
     */
    String[] value();
}