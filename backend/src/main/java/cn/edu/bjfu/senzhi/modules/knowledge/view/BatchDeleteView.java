package cn.edu.bjfu.senzhi.modules.knowledge.view;

import java.util.List;

/** 批量删除结果：成功数量 + 每条失败原因。 */
public record BatchDeleteView(int successCount, List<Failure> failures) {
    public record Failure(String id, String code, String message) {}
}
