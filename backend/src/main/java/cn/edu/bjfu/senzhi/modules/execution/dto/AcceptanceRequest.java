package cn.edu.bjfu.senzhi.modules.execution.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 成果验收：APPROVE 通过并完成任务，RETURN 退回补正。
 * 无论结论如何都必须填写意见，作为退回原因或通过备注留痕。
 */
public record AcceptanceRequest(
        @NotBlank(message = "验收结论不能为空")
        String decision,

        @NotBlank(message = "请填写验收意见")
        @Size(max = 2000, message = "验收意见不能超过2000字")
        String opinion) {
}
