package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 分类列表筛选条件。 */
public record TaxonQuery(String keyword, Long parentId, int page, int pageSize) {}
