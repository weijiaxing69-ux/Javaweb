package cn.edu.bjfu.senzhi.common.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ApiExceptionHandlerTest {

    @Test
    void mapsApiExceptionToHttpStatusAndContractBody() {
        ApiException exception = new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权访问该文件");

        ResponseEntity<ApiResponse<Void>> response = new ApiExceptionHandler().handleApiException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("FORBIDDEN");
        assertThat(response.getBody().message()).isEqualTo("无权访问该文件");
        assertThat(response.getBody().data()).isNull();
    }

    @Test
    void mapsUnexpectedExceptionToContractBodyWithoutLeakingDetails() {
        ResponseEntity<ApiResponse<Void>> response =
                new ApiExceptionHandler().handleUnexpected(new IllegalStateException("secret detail"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(response.getBody().message()).isEqualTo("系统处理失败");
        assertThat(response.getBody().message()).doesNotContain("secret");
    }
}
