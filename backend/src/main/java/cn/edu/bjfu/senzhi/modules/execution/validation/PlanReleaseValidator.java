package cn.edu.bjfu.senzhi.modules.execution.validation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteRecord;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskPlanningContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class PlanReleaseValidator {
    private final ObjectMapper objectMapper;
    private final PlanSpatialValidator spatialValidator;

    public PlanReleaseValidator(ObjectMapper objectMapper, PlanSpatialValidator spatialValidator) {
        this.objectMapper = objectMapper;
        this.spatialValidator = spatialValidator;
    }

    public PlanPublicationSnapshots validateAndCreateSnapshots(TaskPlanningContext context,
                                                               List<PlanSiteRecord> sites,
                                                               JsonNode requirements) {
        validateTaskContext(context);
        if (sites == null) throw invalidContext("计划点列表不可用。");
        if (requirements == null || !requirements.isObject()) throw invalidPlan("采集要求必须是JSON对象。");
        if (sites.isEmpty() && "GROUND".equals(context.executionMethod())) {
            throw invalidPlan("地面任务至少需要一个必到样点。");
        }

        boolean hasRequiredPoint = false;
        Set<String> siteCodes = new HashSet<>();
        for (PlanSiteRecord site : sites) {
            if (!siteCodes.add(site.getCode())) throw invalidPlan("计划点编号必须唯一。");
            JsonNode geometry = readJson(site.getGeometryJson(), "计划点几何数据无效。");
            boolean validType = "POINT".equals(site.getSiteType())
                    ? GeoJsonGeometryValidator.isPoint(geometry)
                    : "LINE".equals(site.getSiteType()) && GeoJsonGeometryValidator.isLineString(geometry);
            if (!validType) throw invalidPlan("计划点几何类型或WGS84坐标无效：" + site.getCode());
            if (site.getMustVisit() != null && site.getMustVisit() && "POINT".equals(site.getSiteType())) {
                hasRequiredPoint = true;
            }
            assertWithinScope(context.boundary(), geometry, "计划点超出任务区域：" + site.getCode());
        }
        if ("GROUND".equals(context.executionMethod()) && !hasRequiredPoint) {
            throw invalidPlan("地面任务至少需要一个必到样点。");
        }

        if ("DRONE".equals(context.executionMethod())) validateDronePlan(context.boundary(), requirements);

        ObjectNode areaSnapshot = objectMapper.createObjectNode();
        areaSnapshot.put("organizationId", context.organizationId());
        areaSnapshot.put("projectId", context.projectId());
        areaSnapshot.put("workAreaId", context.workAreaId());
        if (context.subareaId() == null) areaSnapshot.putNull("subareaId");
        else areaSnapshot.put("subareaId", context.subareaId());
        areaSnapshot.put("boundaryVersion", context.boundaryVersion());
        areaSnapshot.set("boundary", context.boundary().deepCopy());

        ObjectNode taskSnapshot = objectMapper.createObjectNode();
        taskSnapshot.put("taskId", context.taskId());
        taskSnapshot.put("taskNo", context.taskNo());
        taskSnapshot.put("executionMethod", context.executionMethod());
        taskSnapshot.put("startsAt", context.startsAt().toString());
        taskSnapshot.put("endsAt", context.endsAt().toString());
        taskSnapshot.put("taskStatusAtPublish", context.taskStatus());
        if (context.currentPlanId() == null) taskSnapshot.putNull("previousPlanId");
        else taskSnapshot.put("previousPlanId", context.currentPlanId());
        taskSnapshot.set("authorizedAssigneeIds", objectMapper.valueToTree(context.authorizedAssigneeIds()));

        return new PlanPublicationSnapshots(writeJson(areaSnapshot), writeJson(taskSnapshot));
    }

    private void validateTaskContext(TaskPlanningContext context) {
        if (context == null || isBlank(context.taskId()) || isBlank(context.taskNo())
                || isBlank(context.organizationId()) || isBlank(context.projectId())
                || isBlank(context.workAreaId()) || context.boundaryVersion() == null
                || context.boundaryVersion() < 1 || context.boundary() == null
                || context.startsAt() == null || context.endsAt() == null
                || !context.endsAt().isAfter(context.startsAt())) {
            throw invalidContext("成员5返回的任务上下文缺少计划发布所需字段。");
        }
        if (!"DRAFT".equals(context.taskStatus())) {
            throw PlanDraftException.conflict("任务当前状态不允许发布计划。");
        }
        if (!"GROUND".equals(context.executionMethod()) && !"DRONE".equals(context.executionMethod())) {
            throw invalidContext("任务执行方式必须为GROUND或DRONE。");
        }
        List<String> assignees = context.authorizedAssigneeIds();
        if (assignees == null || assignees.isEmpty() || assignees.stream().anyMatch(PlanReleaseValidator::isBlank)
                || new HashSet<>(assignees).size() != assignees.size()) {
            throw invalidPlan("发布前必须有至少一名唯一的授权执行人员。");
        }
        try {
            for (String assigneeId : assignees) {
                if (Long.parseLong(assigneeId) <= 0) throw invalidContext("授权人员编号格式无效。");
            }
            if (Long.parseLong(context.taskId()) <= 0 || Long.parseLong(context.organizationId()) <= 0
                    || Long.parseLong(context.projectId()) <= 0 || Long.parseLong(context.workAreaId()) <= 0
                    || (context.subareaId() != null && Long.parseLong(context.subareaId()) <= 0)) {
                throw invalidContext("任务上下文中包含无效业务编号。");
            }
        } catch (NumberFormatException exception) {
            throw invalidContext("任务上下文中的业务编号必须为正整数。");
        }
        try {
            if (!spatialValidator.isValidBoundary(context.boundary())) {
                throw new IllegalArgumentException("Invalid boundary topology.");
            }
        } catch (IllegalArgumentException exception) {
            throw invalidContext("成员5返回的作业区边界不是有效的WGS84 Polygon/MultiPolygon。");
        }
    }

    private void validateDronePlan(JsonNode boundary, JsonNode requirements) {
        JsonNode drone = requirements.get("drone");
        if (drone == null || !drone.isObject() || !drone.path("enabled").asBoolean(false)) {
            throw invalidPlan("无人机任务必须启用无人机巡查计划。");
        }
        JsonNode surveyArea = drone.get("surveyArea");
        JsonNode takeoffPoint = drone.get("takeoffPoint");
        JsonNode landingPoint = drone.get("landingPoint");
        JsonNode imageRequirements = drone.get("imageRequirements");
        if (!GeoJsonGeometryValidator.isPolygon(surveyArea)
                || !GeoJsonGeometryValidator.isPoint(takeoffPoint)
                || !GeoJsonGeometryValidator.isPoint(landingPoint)
                || imageRequirements == null || !imageRequirements.isObject() || imageRequirements.isEmpty()) {
            throw invalidPlan("无人机发布计划必须包含巡查区、起降点和影像要求。");
        }
        assertWithinScope(boundary, surveyArea, "无人机巡查区超出任务区域。");
        assertWithinScope(boundary, takeoffPoint, "无人机起飞点超出任务区域。");
        assertWithinScope(boundary, landingPoint, "无人机降落点超出任务区域。");
    }

    private void assertWithinScope(JsonNode boundary, JsonNode geometry, String message) {
        try {
            if (!spatialValidator.isWithinTaskBoundary(boundary, geometry)) throw invalidPlan(message);
        } catch (IllegalArgumentException exception) {
            throw invalidPlan("计划几何无效：" + exception.getMessage());
        }
    }

    private JsonNode readJson(String value, String message) {
        try {
            JsonNode node = objectMapper.readTree(value);
            if (node == null) throw invalidPlan(message);
            return node;
        } catch (JsonProcessingException exception) {
            throw invalidPlan(message);
        }
    }

    private String writeJson(JsonNode value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "SNAPSHOT_ERROR",
                    "无法生成计划发布快照。");
        }
    }

    private static boolean isBlank(String value) { return value == null || value.isBlank(); }

    private static PlanDraftException invalidPlan(String message) {
        return PlanDraftException.badRequest(message);
    }

    private static PlanDraftException invalidContext(String message) {
        return new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "INVALID_TASK_CONTEXT", message);
    }
}
