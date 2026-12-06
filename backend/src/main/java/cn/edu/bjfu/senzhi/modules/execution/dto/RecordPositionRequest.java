package cn.edu.bjfu.senzhi.modules.execution.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Location evidence. Actor and execution IDs are always resolved by the server. */
public record RecordPositionRequest(
        @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @NotNull OffsetDateTime measuredAt,
        @DecimalMin("0") @DecimalMax("100000") BigDecimal accuracyM,
        @NotNull @Pattern(regexp = "GPS|SYSTEM|MAP|MANUAL|TEST") String source,
        @Size(max = 32) String siteId,
        JsonNode originalPayload) {
}
