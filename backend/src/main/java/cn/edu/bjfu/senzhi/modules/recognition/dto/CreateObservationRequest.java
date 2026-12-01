package cn.edu.bjfu.senzhi.modules.recognition.dto;

import java.util.List;

public class CreateObservationRequest {

    private String speciesId;
    private String provisionalName;
    private String observedAt;
    private String habitat;
    private String quantity;
    private String description;
    private String longitude;
    private String latitude;
    private String locationSource;
    private String publicRegion;
    private String workAreaId;
    private String executionId;
    private String siteId;
    private String flightId;
    private String identifyTaskId;
    private String visibility;
    private List<String> sampleIds;

    public String getSpeciesId() { return speciesId; }
    public void setSpeciesId(String speciesId) { this.speciesId = speciesId; }
    public String getProvisionalName() { return provisionalName; }
    public void setProvisionalName(String provisionalName) { this.provisionalName = provisionalName; }
    public String getObservedAt() { return observedAt; }
    public void setObservedAt(String observedAt) { this.observedAt = observedAt; }
    public String getHabitat() { return habitat; }
    public void setHabitat(String habitat) { this.habitat = habitat; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLongitude() { return longitude; }
    public void setLongitude(String longitude) { this.longitude = longitude; }
    public String getLatitude() { return latitude; }
    public void setLatitude(String latitude) { this.latitude = latitude; }
    public String getLocationSource() { return locationSource; }
    public void setLocationSource(String locationSource) { this.locationSource = locationSource; }
    public String getPublicRegion() { return publicRegion; }
    public void setPublicRegion(String publicRegion) { this.publicRegion = publicRegion; }
    public String getWorkAreaId() { return workAreaId; }
    public void setWorkAreaId(String workAreaId) { this.workAreaId = workAreaId; }
    public String getExecutionId() { return executionId; }
    public void setExecutionId(String executionId) { this.executionId = executionId; }
    public String getSiteId() { return siteId; }
    public void setSiteId(String siteId) { this.siteId = siteId; }
    public String getFlightId() { return flightId; }
    public void setFlightId(String flightId) { this.flightId = flightId; }
    public String getIdentifyTaskId() { return identifyTaskId; }
    public void setIdentifyTaskId(String identifyTaskId) { this.identifyTaskId = identifyTaskId; }
    public String getVisibility() { return visibility; }
    public void setVisibility(String visibility) { this.visibility = visibility; }
    public List<String> getSampleIds() { return sampleIds; }
    public void setSampleIds(List<String> sampleIds) { this.sampleIds = sampleIds; }
}
