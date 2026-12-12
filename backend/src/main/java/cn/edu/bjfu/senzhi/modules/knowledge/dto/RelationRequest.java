package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/**
 * 知识关系新建/修改请求。
 *
 * <p>审核页面只提交 reviewStatus；Service 会识别为只更新审核状态。</p>
 */
public record RelationRequest(
    Long subjectId,
    String predicate,
    Long objectId,
    String source,
    String reviewStatus
) {}
