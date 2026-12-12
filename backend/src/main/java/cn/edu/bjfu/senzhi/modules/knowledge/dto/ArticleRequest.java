package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 科普文章新建/修改请求。status 只有管理员提交时才会生效。 */
public record ArticleRequest(String title, String body, String source, String status) {}
