package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.time.OffsetDateTime;

public record FieldExceptionView(
        String exceptionId,
        String executionId,
        String siteId,
        String positionId,
        String applicantId,
        String exceptionType,
        String reason,
        boolean waiveArrival,
        boolean waiveMaterial,
        String status,
        String reviewerId,
        String reviewNote,
        OffsetDateTime reviewedAt,
        OffsetDateTime createdAt) {
}
