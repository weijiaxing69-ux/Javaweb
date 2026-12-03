package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.time.OffsetDateTime;
import java.util.List;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;

/** All business IDs are strings; absent draft returns the explicit empty view. */
public record PlanDraftView(
        String taskId, String planId, Integer versionNo, Integer lockVersion, PlanStatus status,
        JsonNode areaSnapshot, JsonNode requirements, JsonNode taskSnapshot,
        List<PlanSiteView> sites, OffsetDateTime updatedAt) {

    public static PlanDraftView empty(String taskId) {
        return new PlanDraftView(taskId, null, null, 0, null,
                JsonNodeFactory.instance.objectNode(), JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(), List.of(), null);
    }
}
