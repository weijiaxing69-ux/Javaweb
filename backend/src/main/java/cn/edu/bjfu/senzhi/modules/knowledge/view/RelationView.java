package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.KnowledgeRelation;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;

/** 知识关系响应视图，额外带出主体/客体节点名称。 */
public record RelationView(
    String id,
    String subjectId,
    String predicate,
    String objectId,
    String source,
    String reviewStatus,
    String updatedAt,
    String subjectName,
    String objectName
) {
    public static RelationView from(KnowledgeRelation relation, String subjectName, String objectName) {
        return new RelationView(
            KnowledgeSupport.idText(relation.getId()),
            KnowledgeSupport.idText(relation.getSubjectId()),
            relation.getPredicate(),
            KnowledgeSupport.idText(relation.getObjectId()),
            relation.getSource(),
            relation.getReviewStatus(),
            KnowledgeSupport.timeText(relation.getUpdatedAt()),
            subjectName,
            objectName
        );
    }
}
