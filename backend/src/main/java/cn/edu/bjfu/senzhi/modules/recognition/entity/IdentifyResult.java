package cn.edu.bjfu.senzhi.modules.recognition.entity;

import java.math.BigDecimal;

public class IdentifyResult {
    private Long id;
    private Long taskId;
    private Long speciesId;
    private String candidateName;
    private BigDecimal score;
    private Integer rankNo;
    private String individualCode;
    private Integer targetCount;
    private String annotation;
    private String rawResult;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getSpeciesId() { return speciesId; }
    public void setSpeciesId(Long speciesId) { this.speciesId = speciesId; }
    public String getCandidateName() { return candidateName; }
    public void setCandidateName(String candidateName) { this.candidateName = candidateName; }
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
    public Integer getRankNo() { return rankNo; }
    public void setRankNo(Integer rankNo) { this.rankNo = rankNo; }
    public String getIndividualCode() { return individualCode; }
    public void setIndividualCode(String individualCode) { this.individualCode = individualCode; }
    public Integer getTargetCount() { return targetCount; }
    public void setTargetCount(Integer targetCount) { this.targetCount = targetCount; }
    public String getAnnotation() { return annotation; }
    public void setAnnotation(String annotation) { this.annotation = annotation; }
    public String getRawResult() { return rawResult; }
    public void setRawResult(String rawResult) { this.rawResult = rawResult; }
}
