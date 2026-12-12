package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.time.OffsetDateTime;

public record FieldExecutionView(
        String taskId,
        String executionId,
        String planId,
        String startedBy,
        OffsetDateTime startedAt) {
}
