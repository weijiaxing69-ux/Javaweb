package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertQuestionRow;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;
import java.util.List;

/** 专家问题视图，列表页 messages 为空，详情页带完整答复记录。 */
public record ExpertQuestionView(
    String id,
    String title,
    String background,
    String status,
    String askerName,
    String assignedExpertName,
    String sourceMessageId,
    String createdAt,
    List<ExpertMessageView> messages
) {
    public static ExpertQuestionView from(ExpertQuestionRow row, List<ExpertMessageView> messages) {
        return new ExpertQuestionView(
            KnowledgeSupport.idText(row.getId()),
            row.getTitle(),
            row.getBackground(),
            row.getStatus(),
            row.getAskerName(),
            row.getAssignedExpertName(),
            KnowledgeSupport.idText(row.getSourceMessageId()),
            KnowledgeSupport.timeText(row.getCreatedAt()),
            messages
        );
    }
}
