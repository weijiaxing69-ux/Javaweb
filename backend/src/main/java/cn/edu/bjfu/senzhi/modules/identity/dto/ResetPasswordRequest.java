package cn.edu.bjfu.senzhi.modules.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 忘记密码：用「账号 + 注册邮箱」作为身份验证要素。
 * 课设环境不接入短信/邮件服务，邮箱验证为最小可行方案；邮件验证码为扩展功能。
 */
public record ResetPasswordRequest(
        @NotBlank(message = "请输入账号")
        String username,

        @NotBlank(message = "请输入注册邮箱")
        String email,

        @NotBlank(message = "请输入新密码")
        @Size(min = 8, max = 64, message = "新密码长度为8至64位")
        String newPassword) {
}
