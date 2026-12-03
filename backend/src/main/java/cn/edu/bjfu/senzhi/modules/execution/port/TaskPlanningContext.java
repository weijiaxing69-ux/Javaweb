package cn.edu.bjfu.senzhi.modules.execution.port;

import java.time.OffsetDateTime;
import java.util.List;
import com.fasterxml.jackson.databind.JsonNode;

/** Trusted task data returned by the fieldwork adapter while holding its plan-publication lock. */
public record TaskPlanningContext(
        String taskId,
        String taskNo,
        String executionMethod,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        String organizationId,
        String projectId,
        String workAreaId,
        String subareaId,
        Integer boundaryVersion,
        JsonNode boundary,
        List<String> authorizedAssigneeIds,
        String taskStatus,
        String currentPlanId) {
}
