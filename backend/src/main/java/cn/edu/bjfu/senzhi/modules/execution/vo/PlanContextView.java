package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.time.OffsetDateTime;
import com.fasterxml.jackson.databind.JsonNode;

public record PlanContextView(
        String taskId,
        String taskNo,
        String executionMethod,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        JsonNode boundary,
        int boundaryVersion,
        String taskStatus,
        String currentPlanId) {
}
