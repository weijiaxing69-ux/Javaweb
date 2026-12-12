package cn.edu.bjfu.senzhi.modules.identity.entity;

import java.time.LocalDateTime;

/**
 * 已审核通过的专家资料。
 * 对应 expert_profile 表。
 */
public class ExpertProfile {

    // 专家资料主键
    private Long id;

    // 对应 sys_user.id
    private Long userId;

    // 审核通过后的专业方向
    private String direction;

    // 审核通过后的专家简介
    private String biography;

    // 专家状态：ACTIVE 或 SUSPENDED
    private String status;

    // 产生当前专家资格的申请 ID
    private Long lastApprovedApplicationId;

    // 专家资格批准时间
    private LocalDateTime approvedAt;

    public ExpertProfile() {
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

    public Long getLastApprovedApplicationId() {
        return lastApprovedApplicationId;
    }

    public void setLastApprovedApplicationId(Long lastApprovedApplicationId) {
        this.lastApprovedApplicationId = lastApprovedApplicationId;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(LocalDateTime approvedAt) {
        this.approvedAt = approvedAt;
    }
}