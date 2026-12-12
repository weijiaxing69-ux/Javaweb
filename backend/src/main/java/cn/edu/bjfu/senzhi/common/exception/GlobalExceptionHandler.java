package cn.edu.bjfu.senzhi.common.exception;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {

        // 让 Servlet 登录检查和角色拦截器的错误也遵守统一响应约定。
        @ExceptionHandler(ResponseStatusException.class)
        public ResponseEntity<ApiResponse<Void>> handleStatus(ResponseStatusException exception) {
                int status = exception.getStatusCode().value();
                String code = switch (status) {
                        case 401 -> "UNAUTHORIZED";
                        case 403 -> "FORBIDDEN";
                        case 404 -> "NOT_FOUND";
                        default -> "HTTP_" + status;
                };
                return ResponseEntity.status(exception.getStatusCode()).body(
                        new ApiResponse<>(code, exception.getReason(), null));
        }

        @ExceptionHandler(IllegalArgumentException.class)
        public ResponseEntity<ApiResponse<Void>> handleIllegalArgument(
                        IllegalArgumentException exception) {
                ApiResponse<Void> response = new ApiResponse<>(
                                "BAD_REQUEST",
                                exception.getMessage(),
                                null);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ApiResponse<Void>> handleValidation(
                        MethodArgumentNotValidException exception) {
                String message = exception.getBindingResult()
                                .getFieldErrors()
                                .stream()
                                .findFirst()
                                .map(error -> error.getDefaultMessage())
                                .orElse("请求参数不正确");

                ApiResponse<Void> response = new ApiResponse<>(
                                "BAD_REQUEST",
                                message,
                                null);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
}
