package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 知识节点新建请求；修改时只允许更新 name/description/source。 */
public record EntityRequest(
    String entityType,
    String name,
    String description,
    String source,
    Long speciesId,
    Long observationId,
    Long articleId
) {}
