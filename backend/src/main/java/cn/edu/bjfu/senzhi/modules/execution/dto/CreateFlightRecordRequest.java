package cn.edu.bjfu.senzhi.modules.execution.dto;

import java.time.LocalDateTime;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Completed flight submitted after landing; operator and execution IDs come from server context. */
public record CreateFlightRecordRequest(
        @NotBlank @Size(max = 48) String flightNo,
        @NotNull LocalDateTime startedAt,
        @NotNull LocalDateTime endedAt,
        @NotBlank @Size(max = 4000) String description,
        @Size(max = 4000) String exceptionNote) {
}
