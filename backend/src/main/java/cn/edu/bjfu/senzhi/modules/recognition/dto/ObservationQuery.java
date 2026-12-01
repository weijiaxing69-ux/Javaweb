package cn.edu.bjfu.senzhi.modules.recognition.dto;

public class ObservationQuery {

    private String status;
    private String speciesId;
    private String observedFrom;
    private String observedTo;
    private String organizationOnly;
    private String page;
    private String pageSize;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSpeciesId() { return speciesId; }
    public void setSpeciesId(String speciesId) { this.speciesId = speciesId; }
    public String getObservedFrom() { return observedFrom; }
    public void setObservedFrom(String observedFrom) { this.observedFrom = observedFrom; }
    public String getObservedTo() { return observedTo; }
    public void setObservedTo(String observedTo) { this.observedTo = observedTo; }
    public String getOrganizationOnly() { return organizationOnly; }
    public void setOrganizationOnly(String organizationOnly) { this.organizationOnly = organizationOnly; }
    public String getPage() { return page; }
    public void setPage(String page) { this.page = page; }
    public String getPageSize() { return pageSize; }
    public void setPageSize(String pageSize) { this.pageSize = pageSize; }
}
