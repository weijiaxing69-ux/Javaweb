package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 专家消息列表投影：补充发言人显示名。
 */
public class ExpertMessageRow extends ExpertMessage {
    /** 发言人显示名。 */
    private String authorName;

    public String getAuthorName() { return authorName; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }
}
