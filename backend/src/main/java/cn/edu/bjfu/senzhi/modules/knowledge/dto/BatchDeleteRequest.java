package cn.edu.bjfu.senzhi.modules.knowledge.dto;

import java.util.List;

/**
 * 批量删除请求。
 *
 * <p>resource 仍使用前端已有的资源名：taxa/species/articles/relations/
 * favorites/chat-sessions。ids 使用 Long 接收，Jackson 会把数字或数字字符串转换过来。</p>
 */
public record BatchDeleteRequest(String resource, List<Long> ids) {}
