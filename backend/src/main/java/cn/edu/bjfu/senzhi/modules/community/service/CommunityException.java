package cn.edu.bjfu.senzhi.modules.community.service;

/** 社区模块业务异常，统一映射为 HTTP 状态码。 */
public class CommunityException extends cn.edu.bjfu.senzhi.common.api.ApiException {
    public CommunityException(int status, String message) { super(status, message); }
    public static CommunityException bad(String message) { return new CommunityException(400, message); }
    public static CommunityException conflict(String message) { return new CommunityException(409, message); }
}
