package cn.edu.bjfu.senzhi.modules.execution.service;

import java.time.OffsetDateTime;
import java.util.List;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.mapper.ExecutionMapper;
import cn.edu.bjfu.senzhi.modules.execution.mapper.PlanDraftMapper;
import cn.edu.bjfu.senzhi.modules.execution.port.CurrentActorPort;
import cn.edu.bjfu.senzhi.modules.execution.port.PlanAccessPort;
import cn.edu.bjfu.senzhi.modules.execution.port.PlanPublicationPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionContext;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskPlanningContext;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskPlanningContextPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Explicit local-demo adapter for task 9001. This is never active in the shared scaffold or
 * production profiles; the team lead replaces these ports with SessionIdentity/TaskService adapters.
 */
@Component
@Profile("local & member6-demo")
public class Member6DemoTaskAdapter implements CurrentActorPort, PlanAccessPort,
        PlanPublicationPort, TaskExecutionPort, TaskPlanningContextPort {
    public static final String DEMO_TASK_ID = "9001";
    private static final long DEMO_ACTOR_ID = 9001L;
    private final PlanDraftMapper planDraftMapper;
    private final ExecutionMapper executionMapper;
    private final ObjectMapper objectMapper;
    private final OffsetDateTime startsAt = OffsetDateTime.now().minusMinutes(30);
    private final OffsetDateTime endsAt = OffsetDateTime.now().plusDays(7);
    private volatile String currentPlanId;
    private volatile String taskStatus = "DRAFT";

    public Member6DemoTaskAdapter(PlanDraftMapper planDraftMapper, ExecutionMapper executionMapper,
                                  ObjectMapper objectMapper) {
        this.planDraftMapper = planDraftMapper;
        this.executionMapper = executionMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public long currentUserId() { return DEMO_ACTOR_ID; }

    @Override
    public void requireCanReadPlan(String taskId) { requireDemoTask(taskId); }

    @Override
    public void requireCanEditPlan(String taskId) {
        requireDemoTask(taskId);
        refreshState();
        if (!"DRAFT".equals(taskStatus)) throw PlanDraftException.conflict("演示任务已有已发布计划，不能再编辑当前版本。");
    }

    @Override
    public TaskPlanningContext requireCanReadPlanningContext(String taskId) {
        requireDemoTask(taskId);
        refreshState();
        return context();
    }

    @Override
    public synchronized TaskPlanningContext lockTaskForPlanPublication(String taskId) {
        requireCanEditPlan(taskId);
        return context();
    }

    @Override
    public synchronized void bindPublishedPlan(String taskId, String planId) {
        requireDemoTask(taskId);
        currentPlanId = planId;
        taskStatus = "PENDING_START";
    }

    @Override
    public synchronized TaskExecutionContext lockTaskForStart(String taskId, long actorId) {
        requireActorTask(taskId, actorId);
        refreshState();
        if (!"PENDING_START".equals(taskStatus) || currentPlanId == null) {
            throw PlanDraftException.conflict("演示任务需要先发布计划，且只能开始一次。");
        }
        return executionContext();
    }

    @Override
    public synchronized void transitionTaskToRunning(String taskId, String planId) {
        requireDemoTask(taskId);
        // The execution row has already been inserted in this transaction, so refreshState()
        // would see it as active and mistake the expected transition for a concurrent start.
        if (!"PENDING_START".equals(taskStatus) || !planId.equals(currentPlanId)) {
            throw PlanDraftException.conflict("演示任务状态或计划版本已变化。");
        }
        taskStatus = "RUNNING";
    }

    @Override
    public TaskExecutionContext requireCanReadExecution(String taskId, long actorId) {
        requireActorTask(taskId, actorId);
        refreshState();
        return executionContext();
    }

    @Override
    public synchronized TaskExecutionContext lockTaskForFlightRecording(String taskId, long actorId) {
        TaskExecutionContext context = requireCanReadExecution(taskId, actorId);
        requireRunning(context);
        if (!"DRONE".equals(context.executionMethod())) throw PlanDraftException.conflict("演示任务不是无人机任务。");
        return context;
    }

    @Override
    public synchronized TaskExecutionContext lockTaskForPositionRecording(String taskId, long actorId) {
        TaskExecutionContext context = requireCanReadExecution(taskId, actorId);
        requireRunning(context);
        return context;
    }

    @Override
    public synchronized TaskExecutionContext lockTaskForExceptionSubmission(String taskId, long actorId) {
        TaskExecutionContext context = requireCanReadExecution(taskId, actorId);
        requireRunning(context);
        return context;
    }

    @Override
    public TaskExecutionContext requireCanReviewExceptions(String taskId, long actorId) {
        // The single local demo actor represents the task manager for the presentation.
        requireActorTask(taskId, actorId);
        refreshState();
        return executionContext();
    }

    @Override
    public synchronized TaskExecutionContext lockTaskForSubmission(String taskId, long actorId) {
        TaskExecutionContext context = requireCanReadExecution(taskId, actorId);
        requireRunning(context);
        return context;
    }

    @Override
    public synchronized TaskExecutionContext lockTaskForAcceptance(String taskId, long actorId) {
        requireActorTask(taskId, actorId);
        refreshState();
        if (!"PENDING_REVIEW".equals(taskStatus) && !"RUNNING".equals(taskStatus)) {
            throw PlanDraftException.conflict("演示任务当前不能验收。");
        }
        return executionContext();
    }

    @Override
    public synchronized void transitionTask(String taskId, String nextStatus, String reason) {
        requireDemoTask(taskId);
        if (reason == null || reason.isBlank()) throw PlanDraftException.badRequest("请填写状态变化原因");
        taskStatus = nextStatus;
    }

    @Override
    public List<Long> taskParticipantUserIds(String taskId) {
        requireDemoTask(taskId);
        return List.of(DEMO_ACTOR_ID);
    }

    private synchronized void refreshState() {
        var versions = planDraftMapper.selectPublishedVersions(Long.valueOf(DEMO_TASK_ID));
        if (versions == null || versions.isEmpty()) {
            currentPlanId = null;
            taskStatus = "DRAFT";
            return;
        }
        currentPlanId = String.valueOf(versions.get(0).getId());
        Long active = executionMapper.selectActiveExecutionId(Long.valueOf(DEMO_TASK_ID), Long.valueOf(currentPlanId));
        taskStatus = active == null ? "PENDING_START" : "RUNNING";
    }

    private TaskPlanningContext context() {
        JsonNode boundary = demoBoundary();
        return new TaskPlanningContext(DEMO_TASK_ID, "DEMO-DRONE-9001", "DRONE", startsAt, endsAt,
                "9001", "9001", "9001", null, 1, boundary, List.of("9001"), taskStatus, currentPlanId);
    }

    private TaskExecutionContext executionContext() {
        return new TaskExecutionContext(DEMO_TASK_ID, "DRONE", taskStatus, currentPlanId);
    }

    private JsonNode demoBoundary() {
        ObjectNode polygon = objectMapper.createObjectNode();
        polygon.put("type", "Polygon");
        ArrayNode rings = polygon.putArray("coordinates");
        ArrayNode ring = rings.addArray();
        ring.add(pair(116.3000, 40.0000));
        ring.add(pair(116.3100, 40.0000));
        ring.add(pair(116.3100, 40.0100));
        ring.add(pair(116.3000, 40.0100));
        ring.add(pair(116.3000, 40.0000));
        return polygon;
    }

    private ArrayNode pair(double longitude, double latitude) {
        ArrayNode pair = objectMapper.createArrayNode();
        pair.add(longitude);
        pair.add(latitude);
        return pair;
    }

    private void requireRunning(TaskExecutionContext context) {
        if (!"RUNNING".equals(context.taskStatus())) throw PlanDraftException.conflict("演示任务尚未开始执行。");
    }

    private void requireActorTask(String taskId, long actorId) {
        requireDemoTask(taskId);
        if (actorId != DEMO_ACTOR_ID) {
            throw new PlanDraftException(HttpStatus.FORBIDDEN, "FORBIDDEN", "演示人员无权操作该任务。");
        }
    }

    private void requireDemoTask(String taskId) {
        if (!DEMO_TASK_ID.equals(taskId)) throw PlanDraftException.notFound("本地演示配置只提供任务编号 9001。");
    }
}
