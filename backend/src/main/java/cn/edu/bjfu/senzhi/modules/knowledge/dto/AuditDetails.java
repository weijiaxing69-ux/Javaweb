package cn.edu.bjfu.senzhi.modules.knowledge.dto;

/** 仅供操作审计 detail 字段使用的强类型结构，避免用 Map 拼临时 JSON。 */
public final class AuditDetails {
    private AuditDetails() {}

    public record Reason(String reason) {}
    public record Favorite(boolean active) {}
    public record Ask(String answerMode, int referenceCount) {}
}
