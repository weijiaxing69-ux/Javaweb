package cn.edu.bjfu.senzhi.modules.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 管理员启用或禁用账号。 */
public record UpdateUserStatusRequest(
        @NotBlank(message = "账号状态不能为空")
        @Pattern(regexp = "ACTIVE|DISABLED", message = "账号状态只能是 ACTIVE 或 DISABLED")
        String status) {
}
