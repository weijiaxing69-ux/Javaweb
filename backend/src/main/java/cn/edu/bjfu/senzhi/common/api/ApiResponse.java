package cn.edu.bjfu.senzhi.common.api;
/**
 * 统一成功响应外壳：{ code, message, data }。
 * 错误响应也保持同样三个字段，由 ApiErrors 生成。
 */
public record ApiResponse<T>(String code, String message, T data) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>("OK", "success", data);
    }
}
