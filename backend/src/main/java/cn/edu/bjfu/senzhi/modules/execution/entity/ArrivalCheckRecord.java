package cn.edu.bjfu.senzhi.modules.execution.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ArrivalCheckRecord {
    private Long id;
    private Long executionId;
    private Long siteId;
    private Long positionId;
    private BigDecimal distanceM;
    private Boolean insideScope;
    private Boolean accuracyOk;
    private String result;
    private String reason;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getPositionId() { return positionId; }
    public void setPositionId(Long positionId) { this.positionId = positionId; }
    public BigDecimal getDistanceM() { return distanceM; }
    public void setDistanceM(BigDecimal distanceM) { this.distanceM = distanceM; }
    public Boolean getInsideScope() { return insideScope; }
    public void setInsideScope(Boolean insideScope) { this.insideScope = insideScope; }
    public Boolean getAccuracyOk() { return accuracyOk; }
    public void setAccuracyOk(Boolean accuracyOk) { this.accuracyOk = accuracyOk; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
