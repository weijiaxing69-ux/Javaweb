package cn.edu.bjfu.senzhi.modules.recognition.dto;

public class SampleQuery {

    private String speciesId;
    private String mediaType;
    private String reviewStatus;
    private String unidentifiedOnly;
    private String organizationOnly;
    private String page;
    private String pageSize;

    public String getSpeciesId() {
        return speciesId;
    }

    public void setSpeciesId(String speciesId) {
        this.speciesId = speciesId;
    }

    public String getMediaType() {
        return mediaType;
    }

    public void setMediaType(String mediaType) {
        this.mediaType = mediaType;
    }

    public String getReviewStatus() {
        return reviewStatus;
    }

    public void setReviewStatus(String reviewStatus) {
        this.reviewStatus = reviewStatus;
    }

    public String getUnidentifiedOnly() {
        return unidentifiedOnly;
    }

    public void setUnidentifiedOnly(String unidentifiedOnly) {
        this.unidentifiedOnly = unidentifiedOnly;
    }

    public String getOrganizationOnly() {
        return organizationOnly;
    }

    public void setOrganizationOnly(String organizationOnly) {
        this.organizationOnly = organizationOnly;
    }

    public String getPage() {
        return page;
    }

    public void setPage(String page) {
        this.page = page;
    }

    public String getPageSize() {
        return pageSize;
    }

    public void setPageSize(String pageSize) {
        this.pageSize = pageSize;
    }
}
