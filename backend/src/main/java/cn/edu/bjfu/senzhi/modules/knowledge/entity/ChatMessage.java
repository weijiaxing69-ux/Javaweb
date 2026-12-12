package cn.edu.bjfu.senzhi.modules.knowledge.entity;

import java.time.LocalDateTime;

/**
 * 问答消息，对应 chat_message 表。
 *
 * <p>message_type 为 USER 或 ASSISTANT；answer_mode 只在助手消息上有值。</p>
 */
public class ChatMessage {
    /** 消息主键，自增。 */
    private Long id;
    /** 所属会话 id。 */
    private Long sessionId;
    /** 消息类型：USER 用户提问、ASSISTANT 助手回答。 */
    private String messageType;
    /** 消息正文。 */
    private String content;
    /** 回答生成方式，仅助手消息有值；当前模板问答为 TEMPLATE。 */
    private String answerMode;
    /** 消息创建时间，用于按时间顺序展示对话。 */
    private LocalDateTime createdAt;
    /** 消息更新时间。 */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }
    public String getMessageType() { return messageType; }
    public void setMessageType(String messageType) { this.messageType = messageType; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getAnswerMode() { return answerMode; }
    public void setAnswerMode(String answerMode) { this.answerMode = answerMode; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
