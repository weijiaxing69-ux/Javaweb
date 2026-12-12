package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 物种列表筛选条件。 */
public record SpeciesQuery(
    String keyword,
    Long taxonId,
    String category,
    String reviewStatus,
    int page,
    int pageSize
) {}
