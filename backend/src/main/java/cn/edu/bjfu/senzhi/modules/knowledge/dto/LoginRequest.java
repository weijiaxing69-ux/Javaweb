package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 登录请求，对应 POST /api/knowledge/session 的 JSON。 */
public record LoginRequest(String username, String password) {}
