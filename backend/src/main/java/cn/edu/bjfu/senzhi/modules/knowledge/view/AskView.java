package cn.edu.bjfu.senzhi.modules.knowledge.view;

import java.util.List;

/** 一次提问的完整响应：会话 ID、用户消息、助手消息和引用。 */
public record AskView(
    String sessionId,
    ChatMessageView userMessage,
    ChatMessageView assistantMessage,
    List<ReferenceView> references,
    boolean expertQuestionSuggested
) {}
