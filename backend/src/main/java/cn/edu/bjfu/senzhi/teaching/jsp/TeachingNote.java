package cn.edu.bjfu.senzhi.teaching.jsp;

/** JSP 动态列表使用的 JavaBean；不可变，更新时创建新对象。 */
public class TeachingNote {
    private final long id;
    private final String title;
    private final String content;
    private final String author;
    private final String updatedAt;

    public TeachingNote(long id, String title, String content, String author, String updatedAt) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.author = author;
        this.updatedAt = updatedAt;
    }

    public long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public String getAuthor() {
        return author;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }
}
