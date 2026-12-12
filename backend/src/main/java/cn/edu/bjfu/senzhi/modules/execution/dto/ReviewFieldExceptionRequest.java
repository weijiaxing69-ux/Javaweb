package cn.edu.bjfu.senzhi.modules.execution.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ReviewFieldExceptionRequest(
        @NotBlank @Pattern(regexp = "APPROVED|REJECTED") String decision,
        @NotBlank @Size(max = 2000) String reviewNote) {
}
