package cn.edu.bjfu.senzhi.modules.recognition.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Observation {

    private Long id;
    private Long recorderId;
    private Long organizationId;
    private Long speciesId;
    private String provisionalName;
    private LocalDateTime observedAt;
    private String habitat;
    private BigDecimal quantity;
    private String description;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String locationSource;
    private String publicRegion;
    private Long workAreaId;
    private Long executionId;
    private Long siteId;
    private Long flightId;
    private Long identifyTaskId;
    private String visibility;
    private String status;
    private LocalDateTime deletedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRecorderId() { return recorderId; }
    public void setRecorderId(Long recorderId) { this.recorderId = recorderId; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getSpeciesId() { return speciesId; }
    public void setSpeciesId(Long speciesId) { this.speciesId = speciesId; }
    public String getProvisionalName() { return provisionalName; }
    public void setProvisionalName(String provisionalName) { this.provisionalName = provisionalName; }
    public LocalDateTime getObservedAt() { return observedAt; }
    public void setObservedAt(LocalDateTime observedAt) { this.observedAt = observedAt; }
    public String getHabitat() { return habitat; }
    public void setHabitat(String habitat) { this.habitat = habitat; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public String getLocationSource() { return locationSource; }
    public void setLocationSource(String locationSource) { this.locationSource = locationSource; }
    public String getPublicRegion() { return publicRegion; }
    public void setPublicRegion(String publicRegion) { this.publicRegion = publicRegion; }
    public Long getWorkAreaId() { return workAreaId; }
    public void setWorkAreaId(Long workAreaId) { this.workAreaId = workAreaId; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getFlightId() { return flightId; }
    public void setFlightId(Long flightId) { this.flightId = flightId; }
    public Long getIdentifyTaskId() { return identifyTaskId; }
    public void setIdentifyTaskId(Long identifyTaskId) { this.identifyTaskId = identifyTaskId; }
    public String getVisibility() { return visibility; }
    public void setVisibility(String visibility) { this.visibility = visibility; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
    public void setDeletedAt(LocalDateTime deletedAt) { this.deletedAt = deletedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
