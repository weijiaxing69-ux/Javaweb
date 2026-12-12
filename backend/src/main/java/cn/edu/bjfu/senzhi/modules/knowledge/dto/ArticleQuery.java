package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 科普文章列表筛选条件。mine=true 时只查当前用户自己的稿件。 */
public record ArticleQuery(String keyword, boolean mine, String status, int page, int pageSize) {}
