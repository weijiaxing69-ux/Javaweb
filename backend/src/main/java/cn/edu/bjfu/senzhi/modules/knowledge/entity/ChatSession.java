package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 知道问答会话，对应 chat_session 表。会话按用户隔离，逻辑删除。</p>
 */
public class ChatSession extends BaseEntity {
    /** 会话所属用户 id，保证每个用户只能看到自己的问答记录。 */
    private Long userId;
    /** 会话标题，前端显示在会话列表中。 */
    private String title;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
}
