package cn.edu.bjfu.senzhi.modules.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank(message = "账号不能为空") @Pattern(regexp = "^[a-zA-Z0-9_]{4,64}$", message = "账号只能包含字母、数字和下划线，长度为4至64位") String username,

        @NotBlank(message = "密码不能为空") @Size(min = 8, max = 64, message = "密码长度为8至64位") String password,

        @NotBlank(message = "姓名不能为空") @Size(max = 80, message = "姓名不能超过80个字符") String displayName,

        @Email(message = "邮箱格式不正确") @Size(max = 254, message = "邮箱长度不能超过254个字符") String email) {
}