package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 知识关系列表筛选条件。 */
public record RelationQuery(
    String keyword,
    Long subjectId,
    Long objectId,
    String reviewStatus,
    int page,
    int pageSize
) {}
