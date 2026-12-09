package cn.edu.bjfu.senzhi.modules.fieldwork.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AddMemberRequest(@NotNull @Positive Long userId) { }
