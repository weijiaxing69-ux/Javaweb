package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.AnswerReference;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;

/** 回答引用视图；entityName/entityType 来自关联知识节点。 */
public record ReferenceView(
    String id,
    String messageId,
    String entityId,
    String note,
    String entityName,
    String entityType,
    String createdAt
) {
    public static ReferenceView from(AnswerReference reference, String entityName, String entityType) {
        return new ReferenceView(
            KnowledgeSupport.idText(reference.getId()),
            KnowledgeSupport.idText(reference.getMessageId()),
            KnowledgeSupport.idText(reference.getEntityId()),
            reference.getNote(),
            entityName,
            entityType,
            KnowledgeSupport.timeText(reference.getCreatedAt())
        );
    }
}
