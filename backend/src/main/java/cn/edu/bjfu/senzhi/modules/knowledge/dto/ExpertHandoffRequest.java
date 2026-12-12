package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 问答转专家求助请求：messageId 是当前会话中未命中知识库的助手消息。 */
public record ExpertHandoffRequest(Long messageId) {}
