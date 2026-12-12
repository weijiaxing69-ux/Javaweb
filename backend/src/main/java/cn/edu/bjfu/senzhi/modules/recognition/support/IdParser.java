package cn.edu.bjfu.senzhi.modules.recognition.support;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import org.springframework.http.HttpStatus;

public final class IdParser {

    private IdParser() {
    }

    public static Long require(String raw, String field) {
        Long value = optional(raw, field);
        if (value == null) {
            throw invalid(field);
        }
        return value;
    }

    public static Long optional(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            if (value <= 0) {
                throw invalid(field);
            }
            return value;
        } catch (NumberFormatException exception) {
            throw invalid(field);
        }
    }

    private static ApiException invalid(String field) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ID", field + " 必须是正整数");
    }
}
