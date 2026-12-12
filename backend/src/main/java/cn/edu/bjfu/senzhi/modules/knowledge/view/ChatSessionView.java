package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatSession;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;
import java.util.List;

/** 问答会话视图；getSession 时会带 messages，列表接口为 null。 */
public record ChatSessionView(
    String id,
    String userId,
    String title,
    String updatedAt,
    List<ChatMessageView> messages
) {
    public static ChatSessionView from(ChatSession session, List<ChatMessageView> messages) {
        return new ChatSessionView(
            KnowledgeSupport.idText(session.getId()),
            KnowledgeSupport.idText(session.getUserId()),
            session.getTitle(),
            KnowledgeSupport.timeText(session.getUpdatedAt()),
            messages
        );
    }
}
