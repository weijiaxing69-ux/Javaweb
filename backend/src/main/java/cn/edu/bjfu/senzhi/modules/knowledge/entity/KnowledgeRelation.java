package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 知识关系（图谱边），对应 knowledge_relation 表。
 *
 * <p>一条记录表示 subject_id -predicate-> object_id；
 * 数据库唯一键和 CHECK 约束保证不重复、不自环。</p>
 */
public class KnowledgeRelation extends BaseEntity {
    /** 主体节点 id，对应 subject_id，是关系的起点。 */
    private Long subjectId;
    /** 关系类型（谓词），例如“栖息于”“取食”。 */
    private String predicate;
    /** 客体节点 id，对应 object_id，是关系的终点。 */
    private Long objectId;
    /** 关系资料来源。 */
    private String source;
    /** 审核状态：PENDING 待审核、APPROVED 已通过、RETURNED 已退回。 */
    private String reviewStatus;

    public Long getSubjectId() { return subjectId; }
    public void setSubjectId(Long subjectId) { this.subjectId = subjectId; }
    public String getPredicate() { return predicate; }
    public void setPredicate(String predicate) { this.predicate = predicate; }
    public Long getObjectId() { return objectId; }
    public void setObjectId(Long objectId) { this.objectId = objectId; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
}
