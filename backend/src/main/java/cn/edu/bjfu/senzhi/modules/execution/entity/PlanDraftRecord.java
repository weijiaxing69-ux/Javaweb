package cn.edu.bjfu.senzhi.modules.execution.entity;

import java.time.LocalDateTime;

/** Database representation of task_plan. JSON values stay textual until converted by the service. */
public class PlanDraftRecord {
    private Long id;
    private Long taskId;
    private String status;
    private Integer lockVersion;
    private Integer versionNo;
    private String areaSnapshot;
    private String requirements;
    private String taskSnapshot;
    private Long publishedBy;
    private LocalDateTime publishedAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getLockVersion() { return lockVersion; }
    public void setLockVersion(Integer lockVersion) { this.lockVersion = lockVersion; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getAreaSnapshot() { return areaSnapshot; }
    public void setAreaSnapshot(String areaSnapshot) { this.areaSnapshot = areaSnapshot; }
    public String getRequirements() { return requirements; }
    public void setRequirements(String requirements) { this.requirements = requirements; }
    public String getTaskSnapshot() { return taskSnapshot; }
    public void setTaskSnapshot(String taskSnapshot) { this.taskSnapshot = taskSnapshot; }
    public Long getPublishedBy() { return publishedBy; }
    public void setPublishedBy(Long publishedBy) { this.publishedBy = publishedBy; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
