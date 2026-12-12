package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.Article;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;

/** 科普文章响应视图。canEdit 由后端根据作者/管理员权限计算。 */
public record ArticleView(
    String id,
    String authorId,
    String title,
    String body,
    String source,
    String status,
    Boolean canEdit,
    String updatedAt
) {
    public static ArticleView from(Article article, boolean canEdit) {
        return new ArticleView(
            KnowledgeSupport.idText(article.getId()),
            KnowledgeSupport.idText(article.getAuthorId()),
            article.getTitle(),
            article.getBody(),
            article.getSource(),
            article.getStatus(),
            canEdit,
            KnowledgeSupport.timeText(article.getUpdatedAt())
        );
    }
}
