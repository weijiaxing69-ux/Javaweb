package cn.edu.bjfu.senzhi.modules.execution.entity;

import java.math.BigDecimal;

/** Database representation of plan_site. */
public class PlanSiteRecord {
    private Long id;
    private Long planId;
    private String code;
    private String name;
    private String siteType;
    private Integer orderNo;
    private String geometryJson;
    private Boolean mustVisit;
    private BigDecimal arrivalRadiusM;
    private BigDecimal maxAccuracyM;
    private Integer minPhotos;
    private Integer minAudio;
    private String instructions;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSiteType() { return siteType; }
    public void setSiteType(String siteType) { this.siteType = siteType; }
    public Integer getOrderNo() { return orderNo; }
    public void setOrderNo(Integer orderNo) { this.orderNo = orderNo; }
    public String getGeometryJson() { return geometryJson; }
    public void setGeometryJson(String geometryJson) { this.geometryJson = geometryJson; }
    public Boolean getMustVisit() { return mustVisit; }
    public void setMustVisit(Boolean mustVisit) { this.mustVisit = mustVisit; }
    public BigDecimal getArrivalRadiusM() { return arrivalRadiusM; }
    public void setArrivalRadiusM(BigDecimal arrivalRadiusM) { this.arrivalRadiusM = arrivalRadiusM; }
    public BigDecimal getMaxAccuracyM() { return maxAccuracyM; }
    public void setMaxAccuracyM(BigDecimal maxAccuracyM) { this.maxAccuracyM = maxAccuracyM; }
    public Integer getMinPhotos() { return minPhotos; }
    public void setMinPhotos(Integer minPhotos) { this.minPhotos = minPhotos; }
    public Integer getMinAudio() { return minAudio; }
    public void setMinAudio(Integer minAudio) { this.minAudio = minAudio; }
    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }
}
