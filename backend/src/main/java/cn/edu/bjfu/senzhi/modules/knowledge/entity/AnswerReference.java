package cn.edu.bjfu.senzhi.modules.knowledge.entity;

import java.time.LocalDateTime;

/**
 * 回答引用，对应 answer_reference 表。
 *
 * <p>助手消息通过它指向真实知识节点，前端据此展示“回答依据”。</p>
 */
public class AnswerReference {
    /** 引用记录主键，自增。 */
    private Long id;
    /** 所属助手消息 id。 */
    private Long messageId;
    /** 被引用的真实知识节点 id，前端据此展示“回答依据”。 */
    private Long entityId;
    /** 引用说明，例如“模板问答匹配”。 */
    private String note;
    /** 引用创建时间。 */
    private LocalDateTime createdAt;
    /** 引用更新时间。 */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMessageId() { return messageId; }
    public void setMessageId(Long messageId) { this.messageId = messageId; }
    public Long getEntityId() { return entityId; }
    public void setEntityId(Long entityId) { this.entityId = entityId; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
