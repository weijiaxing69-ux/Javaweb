package cn.edu.bjfu.senzhi.modules.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 管理员请求授予或撤销的角色编码。 */
public record GrantRoleRequest(
        @NotBlank(message = "角色编码不能为空")
        @Pattern(regexp = "[A-Z_]{2,32}", message = "角色编码格式不正确")
        String roleCode) {
}
