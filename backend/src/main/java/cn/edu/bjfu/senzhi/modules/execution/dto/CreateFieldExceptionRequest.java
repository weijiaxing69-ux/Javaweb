package cn.edu.bjfu.senzhi.modules.execution.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Applicant identity, status and execution ID are set by the server. */
public record CreateFieldExceptionRequest(
        @Size(max = 32) String siteId,
        @Size(max = 32) String positionId,
        @NotBlank @Pattern(regexp = "ARRIVAL_BLOCKED|SITE_UNREACHABLE|WEATHER|MATERIAL_SHORTAGE|OTHER")
        String exceptionType,
        @NotBlank @Size(max = 2000) String reason,
        boolean waiveArrival,
        boolean waiveMaterial) {
}
