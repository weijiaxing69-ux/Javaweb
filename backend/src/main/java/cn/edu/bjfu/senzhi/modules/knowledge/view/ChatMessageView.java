package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatMessage;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;
import java.util.List;

/** 问答消息视图；助手消息额外带 references 引用列表。 */
public record ChatMessageView(
    String id,
    String sessionId,
    String messageType,
    String content,
    String answerMode,
    String createdAt,
    List<ReferenceView> references
) {
    public static ChatMessageView from(ChatMessage message, List<ReferenceView> references) {
        return new ChatMessageView(
            KnowledgeSupport.idText(message.getId()),
            KnowledgeSupport.idText(message.getSessionId()),
            message.getMessageType(),
            message.getContent(),
            message.getAnswerMode(),
            KnowledgeSupport.timeText(message.getCreatedAt()),
            references
        );
    }
}
