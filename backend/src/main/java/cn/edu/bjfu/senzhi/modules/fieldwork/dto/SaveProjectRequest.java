package cn.edu.bjfu.senzhi.modules.fieldwork.dto;

import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SaveProjectRequest(@Positive Long projectId,
                                 @NotBlank String name,
                                 String description,
                                 @NotNull @Positive Long managerUserId,
                                 List<@Positive Long> memberUserIds,
                                 List<@Positive Long> workAreaIds) { }
