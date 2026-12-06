package cn.edu.bjfu.senzhi.modules.execution.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PositionRecordRecord {
    private Long id;
    private Long executionId;
    private Long userId;
    private BigDecimal rawLongitude;
    private BigDecimal rawLatitude;
    private LocalDateTime measuredAt;
    private BigDecimal accuracyM;
    private String source;
    private String coordinateSystem;
    private String originalPayload;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public BigDecimal getRawLongitude() { return rawLongitude; }
    public void setRawLongitude(BigDecimal rawLongitude) { this.rawLongitude = rawLongitude; }
    public BigDecimal getRawLatitude() { return rawLatitude; }
    public void setRawLatitude(BigDecimal rawLatitude) { this.rawLatitude = rawLatitude; }
    public LocalDateTime getMeasuredAt() { return measuredAt; }
    public void setMeasuredAt(LocalDateTime measuredAt) { this.measuredAt = measuredAt; }
    public BigDecimal getAccuracyM() { return accuracyM; }
    public void setAccuracyM(BigDecimal accuracyM) { this.accuracyM = accuracyM; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getCoordinateSystem() { return coordinateSystem; }
    public void setCoordinateSystem(String coordinateSystem) { this.coordinateSystem = coordinateSystem; }
    public String getOriginalPayload() { return originalPayload; }
    public void setOriginalPayload(String originalPayload) { this.originalPayload = originalPayload; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
