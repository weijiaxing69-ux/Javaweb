package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 科普文章，对应 article 表。
 *
 * <p>状态机：DRAFT -> PENDING -> PUBLISHED，审核不通过时进入 RETURNED，
 * 管理员也可以把文章置为 OFFLINE。</p>
 */
public class Article extends BaseEntity {
    /** 作者用户 id，对应 author_id。 */
    private Long authorId;
    /** 文章标题。 */
    private String title;
    /** 文章正文。 */
    private String body;
    /** 资料来源，说明文章内容依据。 */
    private String source;
    /** 文章状态：DRAFT 草稿、PENDING 待审核、PUBLISHED 已发布、RETURNED 已退回、OFFLINE 已下线。 */
    private String status;

    public Long getAuthorId() { return authorId; }
    public void setAuthorId(Long authorId) { this.authorId = authorId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
