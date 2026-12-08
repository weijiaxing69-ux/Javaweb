package cn.edu.bjfu.senzhi.common.api;
/**
 * 业务异常：Service 主动抛出，由 ApiErrors 统一转换成 HTTP 状态码和响应体。
 * 继承 RuntimeException，因此 @Transactional 方法抛出时会触发回滚。
 */
public class ApiException extends RuntimeException {
    /** 希望返回给客户端的 HTTP 状态码，例如 400/401/403/404/409/429。 */
    public final int status;
    public ApiException(int status,String message){super(message);this.status=status;}
    /** 常用快捷方法：参数错误固定返回 400。 */
    public static ApiException bad(String message){return new ApiException(400,message);}
}
