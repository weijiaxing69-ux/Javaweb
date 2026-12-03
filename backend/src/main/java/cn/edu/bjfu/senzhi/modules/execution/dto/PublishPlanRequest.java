package cn.edu.bjfu.senzhi.modules.execution.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record PublishPlanRequest(@NotNull @PositiveOrZero Integer lockVersion) {
}
