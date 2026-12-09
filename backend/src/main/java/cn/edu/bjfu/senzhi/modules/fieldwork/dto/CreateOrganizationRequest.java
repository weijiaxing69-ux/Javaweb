package cn.edu.bjfu.senzhi.modules.fieldwork.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateOrganizationRequest(@NotBlank String name, String description,
                                        @NotNull @Positive Long managerUserId) { }
