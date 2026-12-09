package cn.edu.bjfu.senzhi.modules.fieldwork.dto;

import java.util.List;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record BulkMemberStatusRequest(@NotEmpty List<@Positive Long> userIds, @NotBlank String status) { }
