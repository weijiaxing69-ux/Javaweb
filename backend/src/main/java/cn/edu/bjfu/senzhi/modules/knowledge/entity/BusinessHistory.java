package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 业务变更历史，对应 business_history 表。
 *
 * <p>before_snapshot / after_snapshot 保存实体序列化后的 JSON，
 * from_state / to_state 记录审核状态或文章状态的变化。</p>
 */
public class BusinessHistory {
    /** 历史记录主键，自增。 */
    private Long id;
    /** 对象类型，对应 target_type，例如 SPECIES、ARTICLE、KNOWLEDGE_RELATION。 */
    private String type;
    /** 发生变更的对象 id，对应 target_id。 */
    private Long targetId;
    /** 操作者用户 id，对应 actor_id。 */
    private Long actor;
    /** 操作者当时的角色，对应 actor_role。 */
    private String role;
    /** 变更前状态，对应 from_state，例如审核状态或文章状态。 */
    private String before;
    /** 变更后状态，对应 to_state。 */
    private String after;
    /** 变更原因，对应 reason。 */
    private String reason;
    /** 变更前实体快照 JSON，对应 before_snapshot。 */
    private String oldJson;
    /** 变更后实体快照 JSON，对应 after_snapshot。 */
    private String newJson;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public Long getActor() { return actor; }
    public void setActor(Long actor) { this.actor = actor; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getBefore() { return before; }
    public void setBefore(String before) { this.before = before; }
    public String getAfter() { return after; }
    public void setAfter(String after) { this.after = after; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getOldJson() { return oldJson; }
    public void setOldJson(String oldJson) { this.oldJson = oldJson; }
    public String getNewJson() { return newJson; }
    public void setNewJson(String newJson) { this.newJson = newJson; }
}
