package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 知识节点列表筛选条件。 */
public record EntityQuery(String type, String keyword, int page, int pageSize) {}
