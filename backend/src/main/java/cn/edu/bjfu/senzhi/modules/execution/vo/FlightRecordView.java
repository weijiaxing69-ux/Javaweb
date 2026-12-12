package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.time.OffsetDateTime;

public record FlightRecordView(
        String taskId,
        String executionId,
        String flightId,
        String operatorId,
        String flightNo,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt,
        String description,
        String exceptionNote) {
}
