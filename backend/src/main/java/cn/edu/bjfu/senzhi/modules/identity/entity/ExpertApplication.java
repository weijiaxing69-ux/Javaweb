package cn.edu.bjfu.senzhi.modules.identity.entity;

import java.time.LocalDateTime;

/**
 * 专家认证申请实体类。
 * 对应数据库中的 expert_application 表。
 */
public class ExpertApplication {

    // 申请记录的主键
    private Long id;

    // 提交申请的用户 ID，对应 sys_user.id
    private Long userId;

    // 当前用户的申请批次，例如第一次申请为 1
    private Integer applicationNo;

    // 申请的专业方向
    private String direction;

    // 申请人的个人简介
    private String biography;

    // 申请状态：PENDING、APPROVED、RETURNED、REJECTED
    private String status;

    // 审核该申请的管理员或授权人员 ID
    private Long reviewedBy;

    // 审核完成的时间
    private LocalDateTime reviewedAt;

    // 审核人员填写的意见
    private String reviewNote;

    // JavaBean 要求的无参构造方法
    public ExpertApplication() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Integer getApplicationNo() {
        return applicationNo;
    }

    public void setApplicationNo(Integer applicationNo) {
        this.applicationNo = applicationNo;
    }

    public String getDirection() {
        return direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }

    public String getBiography() {
        return biography;
    }

    public void setBiography(String biography) {
        this.biography = biography;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(Long reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public void setReviewNote(String reviewNote) {
        this.reviewNote = reviewNote;
    }
}