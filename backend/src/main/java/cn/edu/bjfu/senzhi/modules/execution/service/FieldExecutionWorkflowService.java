package cn.edu.bjfu.senzhi.modules.execution.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import cn.edu.bjfu.senzhi.modules.execution.dto.CreateFieldExceptionRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.RecordPositionRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.ReviewFieldExceptionRequest;
import cn.edu.bjfu.senzhi.modules.execution.entity.ArrivalCheckRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.FieldExceptionRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanDraftRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PositionRecordRecord;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.mapper.ExecutionMapper;
import cn.edu.bjfu.senzhi.modules.execution.mapper.PlanDraftMapper;
import cn.edu.bjfu.senzhi.modules.execution.port.CurrentActorPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionContext;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionPort;
import cn.edu.bjfu.senzhi.modules.execution.validation.GeoJsonGeometryValidator;
import cn.edu.bjfu.senzhi.modules.execution.validation.PlanSpatialValidator;
import cn.edu.bjfu.senzhi.modules.execution.vo.FieldExceptionView;
import cn.edu.bjfu.senzhi.modules.execution.vo.FieldExecutionProgressView;
import cn.edu.bjfu.senzhi.modules.execution.vo.PositionCheckView;
import cn.edu.bjfu.senzhi.modules.execution.vo.SiteProgressView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("local")
public class FieldExecutionWorkflowService {
    private static final ZoneId DATABASE_ZONE = ZoneId.of("Asia/Shanghai");
    private static final double EARTH_RADIUS_METERS = 6_371_008.8;
    private static final Set<String> EXCEPTION_TYPES = Set.of(
            "ARRIVAL_BLOCKED", "SITE_UNREACHABLE", "WEATHER", "MATERIAL_SHORTAGE", "OTHER");

    private final ObjectProvider<CurrentActorPort> actorPortProvider;
    private final ObjectProvider<TaskExecutionPort> taskPortProvider;
    private final ExecutionMapper executionMapper;
    private final PlanDraftMapper planDraftMapper;
    private final ObjectMapper objectMapper;
    private final PlanSpatialValidator spatialValidator;
    private final Environment environment;

    public FieldExecutionWorkflowService(ObjectProvider<CurrentActorPort> actorPortProvider,
                                         ObjectProvider<TaskExecutionPort> taskPortProvider,
                                         ExecutionMapper executionMapper,
                                         PlanDraftMapper planDraftMapper,
                                         ObjectMapper objectMapper,
                                         PlanSpatialValidator spatialValidator,
                                         Environment environment) {
        this.actorPortProvider = actorPortProvider;
        this.taskPortProvider = taskPortProvider;
        this.executionMapper = executionMapper;
        this.planDraftMapper = planDraftMapper;
        this.objectMapper = objectMapper;
        this.spatialValidator = spatialValidator;
        this.environment = environment;
    }

    @Transactional(readOnly = true)
    public FieldExecutionProgressView getProgress(String taskId) {
        long numericTaskId = parseId(taskId, "taskId");
        ActorAndPort access = requireAccess();
        TaskExecutionContext context = access.taskPort().requireCanReadExecution(taskId, access.actorId());
        validateContext(taskId, context);
        if (context.currentPlanId() == null) {
            return new FieldExecutionProgressView(taskId, null, null, context.taskStatus(), 0, 0, List.of());
        }
        long planId = parseId(context.currentPlanId(), "currentPlanId");
        PlanDraftRecord published = planDraftMapper.selectPublishedVersion(numericTaskId, planId);
        if (published == null) throw PlanDraftException.notFound("没有找到当前已发布计划。");
        Long executionId = executionMapper.selectActiveExecutionId(numericTaskId, planId);
        Map<Long, ArrivalCheckRecord> latest = new HashMap<>();
        if (executionId != null) {
            for (ArrivalCheckRecord check : executionMapper.selectLatestArrivalChecksByExecutionId(executionId)) {
                latest.put(check.getSiteId(), check);
            }
        }
        List<SiteProgressView> sites = new ArrayList<>();
        int required = 0;
        int passed = 0;
        for (PlanSiteRecord site : planDraftMapper.selectSitesByPlanId(planId)) {
            ArrivalCheckRecord check = latest.get(site.getId());
            boolean mustVisit = Boolean.TRUE.equals(site.getMustVisit()) && "POINT".equals(site.getSiteType());
            if (mustVisit) {
                required++;
                if (check != null && "PASSED".equals(check.getResult())) passed++;
            }
            sites.add(new SiteProgressView(String.valueOf(site.getId()), site.getCode(), site.getName(),
                    site.getSiteType(), readJson(site.getGeometryJson()), mustVisit, site.getArrivalRadiusM(),
                    site.getMaxAccuracyM(), check == null ? "NOT_CHECKED" : check.getResult(),
                    check == null ? null : check.getDistanceM(), check != null && Boolean.TRUE.equals(check.getAccuracyOk()),
                    check == null ? null : toOffset(check.getCreatedAt())));
        }
        return new FieldExecutionProgressView(taskId, context.currentPlanId(),
                executionId == null ? null : String.valueOf(executionId), context.taskStatus(), required, passed, sites);
    }

    @Transactional
    public PositionCheckView recordPosition(String taskId, RecordPositionRequest request) {
        long numericTaskId = parseId(taskId, "taskId");
        ActorAndPort access = requireAccess();
        TaskExecutionContext context = access.taskPort().lockTaskForPositionRecording(taskId, access.actorId());
        validateRunningContext(taskId, context);
        if ("TEST".equals(request.source()) && !environment.acceptsProfiles(Profiles.of("member6-demo"))) {
            throw new PlanDraftException(HttpStatus.FORBIDDEN, "TEST_LOCATION_DISABLED",
                    "测试坐标仅能在成员6本地演示配置中使用。");
        }
        if (request.measuredAt().isAfter(OffsetDateTime.now().plusMinutes(5))) {
            throw PlanDraftException.badRequest("定位时间不能晚于当前时间超过5分钟。");
        }

        long planId = parseId(context.currentPlanId(), "currentPlanId");
        Long executionId = executionMapper.selectActiveExecutionId(numericTaskId, planId);
        if (executionId == null) throw PlanDraftException.conflict("任务还没有活动执行批次，请先开始任务。");
        PlanDraftRecord published = requirePublishedPlan(numericTaskId, planId);
        PlanSiteRecord site = request.siteId() == null || request.siteId().isBlank()
                ? null : requirePointSite(planId, parseId(request.siteId(), "siteId"));

        PositionRecordRecord position = new PositionRecordRecord();
        position.setExecutionId(executionId);
        position.setUserId(access.actorId());
        position.setRawLongitude(request.longitude());
        position.setRawLatitude(request.latitude());
        position.setMeasuredAt(request.measuredAt().atZoneSameInstant(DATABASE_ZONE).toLocalDateTime());
        position.setAccuracyM(request.accuracyM());
        position.setSource(request.source());
        position.setCoordinateSystem("WGS84");
        position.setOriginalPayload(writeJson(request.originalPayload()));
        executionMapper.insertPosition(position);
        if (position.getId() == null) {
            throw persistenceError("保存定位记录后未取得定位编号。");
        }

        if (site == null) {
            return new PositionCheckView(String.valueOf(position.getId()), String.valueOf(executionId), null,
                    request.longitude(), request.latitude(), request.accuracyM(), request.source(), null,
                    true, false, "RECORDED", "定位证据已保存；选择一个必到样点后可进行到达核验。",
                    request.measuredAt());
        }

        double distance = distanceToSite(request.longitude(), request.latitude(), site);
        boolean insideScope = insidePublishedBoundary(published, request.longitude(), request.latitude());
        boolean accurateSource = "GPS".equals(request.source()) || "SYSTEM".equals(request.source())
                || "TEST".equals(request.source());
        boolean accuracyOk = accurateSource && request.accuracyM() != null
                && request.accuracyM().compareTo(site.getMaxAccuracyM()) <= 0;
        boolean insideArrivalRadius = BigDecimal.valueOf(distance).compareTo(site.getArrivalRadiusM()) <= 0;
        boolean success = insideScope && accuracyOk && insideArrivalRadius;
        List<String> reasons = new ArrayList<>();
        if (!insideScope) reasons.add("位置超出任务区域");
        if (!insideArrivalRadius) reasons.add("距离计划点超过" + site.getArrivalRadiusM() + "米");
        if (!accuracyOk) reasons.add("定位精度不足或来源不是GPS");
        if (success) reasons.add("位置、距离和精度均符合计划要求");

        ArrivalCheckRecord check = new ArrivalCheckRecord();
        check.setExecutionId(executionId);
        check.setSiteId(site.getId());
        check.setPositionId(position.getId());
        check.setDistanceM(BigDecimal.valueOf(distance).setScale(2, RoundingMode.HALF_UP));
        check.setInsideScope(insideScope);
        check.setAccuracyOk(accuracyOk);
        check.setResult(success ? "PASSED" : "FAILED");
        check.setReason(String.join("；", reasons));
        executionMapper.insertArrivalCheck(check);
        return new PositionCheckView(String.valueOf(position.getId()), String.valueOf(executionId),
                String.valueOf(site.getId()), request.longitude(), request.latitude(), request.accuracyM(),
                request.source(), check.getDistanceM(), insideScope, accuracyOk, check.getResult(),
                check.getReason(), request.measuredAt());
    }

    @Transactional(readOnly = true)
    public List<FieldExceptionView> listExceptions(String taskId) {
        long numericTaskId = parseId(taskId, "taskId");
        ActorAndPort access = requireAccess();
        TaskExecutionContext context = access.taskPort().requireCanReadExecution(taskId, access.actorId());
        validateContext(taskId, context);
        if (context.currentPlanId() == null) return List.of();
        Long executionId = executionMapper.selectActiveExecutionId(numericTaskId,
                parseId(context.currentPlanId(), "currentPlanId"));
        if (executionId == null) return List.of();
        return executionMapper.selectExceptionsByExecutionId(executionId).stream().map(this::toView).toList();
    }

    @Transactional
    public FieldExceptionView applyException(String taskId, CreateFieldExceptionRequest request) {
        long numericTaskId = parseId(taskId, "taskId");
        ActorAndPort access = requireAccess();
        TaskExecutionContext context = access.taskPort().lockTaskForExceptionSubmission(taskId, access.actorId());
        validateRunningContext(taskId, context);
        long planId = parseId(context.currentPlanId(), "currentPlanId");
        Long executionId = executionMapper.selectActiveExecutionId(numericTaskId, planId);
        if (executionId == null) throw PlanDraftException.conflict("任务还没有活动执行批次。");
        Long siteId = request.siteId() == null || request.siteId().isBlank()
                ? null : parseId(request.siteId(), "siteId");
        if (siteId != null) requireSite(planId, siteId);
        Long positionId = request.positionId() == null || request.positionId().isBlank()
                ? null : parseId(request.positionId(), "positionId");
        if (positionId != null && executionMapper.selectPositionByIdAndExecution(positionId, executionId) == null) {
            throw PlanDraftException.badRequest("所选定位记录不属于当前执行批次。");
        }
        if (!EXCEPTION_TYPES.contains(request.exceptionType())) {
            throw PlanDraftException.badRequest("异常类型无效。");
        }
        FieldExceptionRecord record = new FieldExceptionRecord();
        record.setExecutionId(executionId);
        record.setSiteId(siteId);
        record.setPositionId(positionId);
        record.setApplicantId(access.actorId());
        record.setExceptionType(request.exceptionType());
        record.setReason(request.reason().trim());
        record.setWaiveArrival(request.waiveArrival());
        record.setWaiveMaterial(request.waiveMaterial());
        executionMapper.insertFieldException(record);
        if (record.getId() == null) throw persistenceError("保存例外申请后未取得记录编号。");
        return toView(executionMapper.selectExceptionByIdAndExecution(record.getId(), executionId));
    }

    @Transactional
    public FieldExceptionView reviewException(String taskId, String exceptionId,
                                              ReviewFieldExceptionRequest request) {
        long numericTaskId = parseId(taskId, "taskId");
        long numericExceptionId = parseId(exceptionId, "exceptionId");
        ActorAndPort access = requireAccess();
        TaskExecutionContext context = access.taskPort().requireCanReviewExceptions(taskId, access.actorId());
        validateContext(taskId, context);
        if (context.currentPlanId() == null) throw PlanDraftException.notFound("当前任务没有已发布计划。");
        Long executionId = executionMapper.selectActiveExecutionId(numericTaskId,
                parseId(context.currentPlanId(), "currentPlanId"));
        if (executionId == null) throw PlanDraftException.notFound("当前任务没有活动执行批次。");
        FieldExceptionRecord existing = executionMapper.selectExceptionByIdAndExecution(numericExceptionId, executionId);
        if (existing == null) throw PlanDraftException.notFound("例外申请不存在。");
        if (!"PENDING".equals(existing.getStatus())) throw PlanDraftException.conflict("该例外已处理。");
        int updated = executionMapper.updateExceptionReview(numericExceptionId, executionId, access.actorId(),
                request.decision(), request.reviewNote().trim(), LocalDateTime.now(DATABASE_ZONE));
        if (updated != 1) throw PlanDraftException.conflict("例外申请已被其他人处理，请刷新后重试。");
        return toView(executionMapper.selectExceptionByIdAndExecution(numericExceptionId, executionId));
    }

    private ActorAndPort requireAccess() {
        CurrentActorPort actorPort = actorPortProvider.getIfAvailable();
        TaskExecutionPort taskPort = taskPortProvider.getIfAvailable();
        if (actorPort == null || taskPort == null) throw PlanDraftException.executionIntegrationRequired();
        long actorId = actorPort.currentUserId();
        if (actorId <= 0) throw new PlanDraftException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "请先登录。");
        return new ActorAndPort(actorId, taskPort);
    }

    private void validateRunningContext(String taskId, TaskExecutionContext context) {
        validateContext(taskId, context);
        if (!"RUNNING".equals(context.taskStatus())) {
            throw PlanDraftException.conflict("只有执行中的任务可以记录现场定位或申请例外。");
        }
        parseId(context.currentPlanId(), "currentPlanId");
    }

    private void validateContext(String taskId, TaskExecutionContext context) {
        if (context == null || !taskId.equals(context.taskId())) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "INVALID_TASK_CONTEXT",
                    "任务服务返回的执行上下文与请求不一致。");
        }
    }

    private PlanDraftRecord requirePublishedPlan(long taskId, long planId) {
        PlanDraftRecord plan = planDraftMapper.selectPublishedVersion(taskId, planId);
        if (plan == null) throw PlanDraftException.notFound("当前计划版本不存在或尚未发布。");
        return plan;
    }

    private PlanSiteRecord requirePointSite(long planId, long siteId) {
        PlanSiteRecord site = requireSite(planId, siteId);
        if (!"POINT".equals(site.getSiteType())) throw PlanDraftException.badRequest("到达核验只能选择POINT样点。");
        return site;
    }

    private PlanSiteRecord requireSite(long planId, long siteId) {
        return planDraftMapper.selectSitesByPlanId(planId).stream()
                .filter(site -> Long.valueOf(siteId).equals(site.getId())).findFirst()
                .orElseThrow(() -> PlanDraftException.badRequest("所选计划点不属于当前已发布计划。"));
    }

    private double distanceToSite(BigDecimal longitude, BigDecimal latitude, PlanSiteRecord site) {
        JsonNode geometry = readJson(site.getGeometryJson());
        if (!GeoJsonGeometryValidator.isPoint(geometry)) throw PlanDraftException.badRequest("计划样点坐标无效。");
        JsonNode coordinates = geometry.get("coordinates");
        return haversine(longitude.doubleValue(), latitude.doubleValue(),
                coordinates.get(0).asDouble(), coordinates.get(1).asDouble());
    }

    private boolean insidePublishedBoundary(PlanDraftRecord plan, BigDecimal longitude, BigDecimal latitude) {
        JsonNode snapshot = readJson(plan.getAreaSnapshot());
        JsonNode boundary = snapshot == null ? null : snapshot.get("boundary");
        var point = objectMapper.createObjectNode();
        point.put("type", "Point");
        var coordinates = point.putArray("coordinates");
        coordinates.add(longitude);
        coordinates.add(latitude);
        try {
            return spatialValidator.isWithinTaskBoundary(boundary, point);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private double haversine(double lon1, double lat1, double lon2, double lat2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double boundedA = Math.min(1.0, Math.max(0.0, a));
        return EARTH_RADIUS_METERS * 2 * Math.atan2(Math.sqrt(boundedA), Math.sqrt(1 - boundedA));
    }

    private JsonNode readJson(String value) {
        try {
            return value == null ? null : objectMapper.readTree(value);
        } catch (JsonProcessingException exception) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR", "数据库中的几何数据无效。");
        }
    }

    private String writeJson(JsonNode value) {
        try {
            return value == null || value.isNull() ? null : objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw PlanDraftException.badRequest("定位原始信息无法保存。");
        }
    }

    private FieldExceptionView toView(FieldExceptionRecord record) {
        if (record == null) throw persistenceError("保存或读取例外申请失败。");
        return new FieldExceptionView(String.valueOf(record.getId()), String.valueOf(record.getExecutionId()),
                record.getSiteId() == null ? null : String.valueOf(record.getSiteId()),
                record.getPositionId() == null ? null : String.valueOf(record.getPositionId()),
                String.valueOf(record.getApplicantId()), record.getExceptionType(), record.getReason(),
                Boolean.TRUE.equals(record.getWaiveArrival()), Boolean.TRUE.equals(record.getWaiveMaterial()),
                record.getStatus(), record.getReviewerId() == null ? null : String.valueOf(record.getReviewerId()),
                record.getReviewNote(), toOffset(record.getReviewedAt()), toOffset(record.getCreatedAt()));
    }

    private OffsetDateTime toOffset(LocalDateTime value) {
        return value == null ? null : value.atZone(DATABASE_ZONE).toOffsetDateTime();
    }

    private long parseId(String value, String field) {
        if (value == null || !value.matches("[1-9][0-9]{0,18}")) throw PlanDraftException.badRequest(field + "必须是正整数。");
        try { return Long.parseLong(value); }
        catch (NumberFormatException exception) { throw PlanDraftException.badRequest(field + "超出支持范围。"); }
    }

    private PlanDraftException persistenceError(String message) {
        return new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR", message);
    }

    private record ActorAndPort(long actorId, TaskExecutionPort taskPort) { }
}
