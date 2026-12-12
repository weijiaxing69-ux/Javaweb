package cn.edu.bjfu.senzhi.common.api;

import org.springframework.http.HttpStatus;

/** 公共业务异常：兼容两位成员原有调用写法，避免同包同名类冲突。 */
public class ApiException extends RuntimeException {
    public final int status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status.value();
        this.code = code;
    }

    public ApiException(int status, String message) {
        this(HttpStatus.valueOf(status), switch (status) {
            case 400 -> "BAD_REQUEST";
            case 401 -> "UNAUTHORIZED";
            case 403 -> "FORBIDDEN";
            case 404 -> "NOT_FOUND";
            case 409 -> "CONFLICT";
            case 429 -> "TOO_MANY_REQUESTS";
            default -> "HTTP_" + status;
        }, message);
    }

    public HttpStatus getStatus() { return HttpStatus.valueOf(status); }
    public String getCode() { return code; }
    public static ApiException bad(String message) { return new ApiException(400, message); }
}
