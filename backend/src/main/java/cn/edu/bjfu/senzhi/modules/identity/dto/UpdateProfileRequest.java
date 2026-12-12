package cn.edu.bjfu.senzhi.modules.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 当前登录用户可修改的个人资料字段。 */
public record UpdateProfileRequest(
        @NotBlank(message = "显示名称不能为空")
        @Size(max = 80, message = "显示名称不能超过80个字符")
        String displayName,

        @Email(message = "邮箱格式不正确")
        @Size(max = 254, message = "邮箱长度不能超过254个字符")
        String email) {
}
