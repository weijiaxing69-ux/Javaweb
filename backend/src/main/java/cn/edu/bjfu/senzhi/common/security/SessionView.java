package cn.edu.bjfu.senzhi.common.security;

import java.util.List;

/** 登录接口和 /session 接口的强类型响应。 */
public record SessionView(
    String id,
    String name,
    List<String> roles,
    boolean admin,
    String csrfToken
) {}
