package cn.edu.bjfu.senzhi.modules.fieldwork.dto;

import jakarta.validation.constraints.NotBlank;

public record WorkAreaStatusRequest(@NotBlank String status) { }
