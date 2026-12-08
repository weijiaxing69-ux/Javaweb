package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.KnowledgeEntity;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;

/**
 * 知识节点响应视图。
 *
 * <p>articleStatus 不是节点表字段，而是节点关联文章的状态；
 * 前端据此提示“草稿/已发布/已删除”。</p>
 */
public record EntityView(
    String id,
    String entityType,
    String name,
    String description,
    String source,
    String speciesId,
    String observationId,
    String articleId,
    String articleStatus,
    String updatedAt
) {
    public static EntityView from(KnowledgeEntity entity, String articleStatus) {
        return new EntityView(
            KnowledgeSupport.idText(entity.getId()),
            entity.getEntityType(),
            entity.getName(),
            entity.getDescription(),
            entity.getSource(),
            KnowledgeSupport.idText(entity.getSpeciesId()),
            KnowledgeSupport.idText(entity.getObservationId()),
            KnowledgeSupport.idText(entity.getArticleId()),
            articleStatus,
            KnowledgeSupport.timeText(entity.getUpdatedAt())
        );
    }
}
