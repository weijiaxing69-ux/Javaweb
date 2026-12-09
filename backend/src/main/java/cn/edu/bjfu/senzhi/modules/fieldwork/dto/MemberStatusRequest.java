package cn.edu.bjfu.senzhi.modules.fieldwork.dto;

import jakarta.validation.constraints.NotBlank;

public record MemberStatusRequest(@NotBlank String status) { }
