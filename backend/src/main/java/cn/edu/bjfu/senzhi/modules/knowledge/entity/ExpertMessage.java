package cn.edu.bjfu.senzhi.modules.knowledge.entity;

import java.time.LocalDateTime;

/**
 * 专家答复/补充消息，对应 expert_message 表。
 */
public class ExpertMessage {
    /** 消息主键，自增。 */
    private Long id;
    /** 所属专家问题。 */
    private Long questionId;
    /** 实际发言人，对应 sys_user.id。 */
    private Long authorId;
    /** 消息类型：REPLY 答复、SUPPLEMENT 补充、REQUEST_SUPPLEMENT 要求补充。 */
    private String messageType;
    /** 消息正文。 */
    private String content;
    /** 创建时间。 */
    private LocalDateTime createdAt;
    /** 更新时间。 */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getQuestionId() { return questionId; }
    public void setQuestionId(Long questionId) { this.questionId = questionId; }
    public Long getAuthorId() { return authorId; }
    public void setAuthorId(Long authorId) { this.authorId = authorId; }
    public String getMessageType() { return messageType; }
    public void setMessageType(String messageType) { this.messageType = messageType; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
