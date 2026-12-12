package cn.edu.bjfu.senzhi.modules.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 管理员审核专家认证申请时提交的数据。
 */
public class ExpertApplicationReviewRequest {

    // 只能审核为通过、退回或拒绝
    @NotBlank(message = "审核结果不能为空")
    @Pattern(regexp = "APPROVED|RETURNED|REJECTED", message = "审核结果不正确")
    private String decision;

    // 管理员填写的审核意见
    @Size(max = 2000, message = "审核意见不能超过2000个字符")
    private String reviewNote;

    public ExpertApplicationReviewRequest() {
    }

    public String getDecision() {
        return decision;
    }

    public void setDecision(String decision) {
        this.decision = decision;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public void setReviewNote(String reviewNote) {
        this.reviewNote = reviewNote;
    }
}