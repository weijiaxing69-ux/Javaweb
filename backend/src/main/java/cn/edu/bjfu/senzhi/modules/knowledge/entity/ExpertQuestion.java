package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 专家问题，对应 expert_question 表。
 *
 * <p>知识问答未命中时，用户可把该轮对话转成专家问题；source_message_id
 * 指向原会话中的智能回答。问题分派和答复由成员4的社区模块共用同一张表。</p>
 */
public class ExpertQuestion extends BaseEntity {
    /** 提问人，对应 sys_user.id。 */
    private Long askerId;
    /** 问题标题，通常取用户原始问题，最多 200 字。 */
    private String title;
    /** 问题背景，包含用户问题和智能回答，供专家判断。 */
    private String background;
    /** 当前受理专家，对应 expert_profile.id；未分派时为空。 */
    private Long assignedExpertId;
    /** 问题状态：UNASSIGNED/PENDING_ACCEPT/PROCESSING/WAITING_SUPPLEMENT/ANSWERED/CLOSED。 */
    private String status;
    /** 是否授权公开。 */
    private Boolean isPublic;
    /** 来源识别任务，可空。 */
    private Long sourceIdentifyId;
    /** 来源观察记录，可空。 */
    private Long sourceObservationId;
    /** 来源智能回答消息，对应 chat_message.id。 */
    private Long sourceMessageId;

    public Long getAskerId() { return askerId; }
    public void setAskerId(Long askerId) { this.askerId = askerId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBackground() { return background; }
    public void setBackground(String background) { this.background = background; }
    public Long getAssignedExpertId() { return assignedExpertId; }
    public void setAssignedExpertId(Long assignedExpertId) { this.assignedExpertId = assignedExpertId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Boolean getIsPublic() { return isPublic; }
    public void setIsPublic(Boolean isPublic) { this.isPublic = isPublic; }
    public Long getSourceIdentifyId() { return sourceIdentifyId; }
    public void setSourceIdentifyId(Long sourceIdentifyId) { this.sourceIdentifyId = sourceIdentifyId; }
    public Long getSourceObservationId() { return sourceObservationId; }
    public void setSourceObservationId(Long sourceObservationId) { this.sourceObservationId = sourceObservationId; }
    public Long getSourceMessageId() { return sourceMessageId; }
    public void setSourceMessageId(Long sourceMessageId) { this.sourceMessageId = sourceMessageId; }
}
