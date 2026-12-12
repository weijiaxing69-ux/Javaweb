package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertMessageRow;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;

/** 专家答复消息视图。 */
public record ExpertMessageView(
    String id,
    String messageType,
    String authorName,
    String content,
    String createdAt
) {
    public static ExpertMessageView from(ExpertMessageRow row) {
        return new ExpertMessageView(
            KnowledgeSupport.idText(row.getId()),
            row.getMessageType(),
            row.getAuthorName(),
            row.getContent(),
            KnowledgeSupport.timeText(row.getCreatedAt())
        );
    }
}
