package cn.edu.bjfu.senzhi.modules.execution.entity;

import java.time.LocalDateTime;

public class FieldExceptionRecord {
    private Long id;
    private Long executionId;
    private Long siteId;
    private Long positionId;
    private Long applicantId;
    private String exceptionType;
    private String reason;
    private Boolean waiveArrival;
    private Boolean waiveMaterial;
    private String status;
    private Long reviewerId;
    private String reviewNote;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getPositionId() { return positionId; }
    public void setPositionId(Long positionId) { this.positionId = positionId; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Boolean getWaiveArrival() { return waiveArrival; }
    public void setWaiveArrival(Boolean waiveArrival) { this.waiveArrival = waiveArrival; }
    public Boolean getWaiveMaterial() { return waiveMaterial; }
    public void setWaiveMaterial(Boolean waiveMaterial) { this.waiveMaterial = waiveMaterial; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewNote() { return reviewNote; }
    public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
