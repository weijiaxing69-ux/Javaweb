package cn.edu.bjfu.senzhi.modules.fieldwork.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.execution.port.CurrentActorPort;
import cn.edu.bjfu.senzhi.modules.execution.port.PlanAccessPort;
import cn.edu.bjfu.senzhi.modules.execution.port.PlanPublicationPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionContext;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskPlanningContext;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskPlanningContextPort;
import cn.edu.bjfu.senzhi.modules.fieldwork.mapper.FieldworkMapper;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.FieldworkIdentity.Actor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Bridges member 5's task scopes to member 6's plan and execution ports. */
@Service
@ConditionalOnProperty(name = "senzhi.fieldwork.enabled", havingValue = "true")
public class ExecutionIntegrationAdapter implements CurrentActorPort, PlanAccessPort,
        PlanPublicationPort, TaskExecutionPort, TaskPlanningContextPort {
    private final FieldworkIdentity identity;
    private final FieldworkService fieldwork;
    private final FieldworkMapper mapper;
    private final TaskService tasks;
    private final ObjectMapper json;

    public ExecutionIntegrationAdapter(FieldworkIdentity identity, FieldworkService fieldwork,
            FieldworkMapper mapper, TaskService tasks, ObjectMapper json) {
        this.identity = identity;
        this.fieldwork = fieldwork;
        this.mapper = mapper;
        this.tasks = tasks;
        this.json = json;
    }

    @Override public long currentUserId() { return actor().id(); }

    @Override public void requireCanReadPlan(String taskId) {
        Actor actor = actor();
        fieldwork.read(actor, "field_task", findTask(taskId, false));
    }

    @Override public void requireCanEditPlan(String taskId) {
        Actor actor = actor();
        Map<String, Object> task = findTask(taskId, false);
        fieldwork.manage(actor, "field_task", task);
        if (!"DRAFT".equals(task.get("status"))) throw new FieldworkException(409, "只有草稿状态任务可以编辑计划");
    }

    @Override @Transactional
    public TaskPlanningContext lockTaskForPlanPublication(String taskId) {
        Actor actor = actor();
        Map<String, Object> task = findTask(taskId, true);
        fieldwork.manage(actor, "field_task", task);
        if (!"DRAFT".equals(task.get("status"))) throw new FieldworkException(409, "只有草稿状态任务可以发布计划");
        return planningContext(actor, Long.parseLong(taskId));
    }

    @Override @Transactional
    public void bindPublishedPlan(String taskId, String planId) {
        tasks.bindPublishedPlan(Long.parseLong(taskId), Long.parseLong(planId));
    }

    @Override public TaskPlanningContext requireCanReadPlanningContext(String taskId) {
        Actor actor = actor();
        fieldwork.read(actor, "field_task", findTask(taskId, false));
        return planningContext(actor, Long.parseLong(taskId));
    }

    @Override @Transactional
    public TaskExecutionContext lockTaskForStart(String taskId, long actorId) {
        Actor actor = requireActor(actorId);
        Map<String, Object> task = findTask(taskId, true);
        fieldwork.read(actor, "field_task", task);
        if (!"PENDING_START".equals(task.get("status"))) throw new FieldworkException(409, "任务当前状态不允许开始执行");
        requireAcceptedAssignee(actor, taskId);
        return executionContext(taskId, task);
    }

    @Override @Transactional
    public void transitionTaskToRunning(String taskId, String planId) {
        Map<String, Object> task = findTask(taskId, true);
        if (!Objects.equals(String.valueOf(task.get("current_plan_id")), planId)) {
            throw new FieldworkException(409, "任务的当前发布计划已变化，请刷新后重试");
        }
        tasks.transition(Long.parseLong(taskId), "RUNNING", "开始现场执行");
    }

    @Override public TaskExecutionContext requireCanReadExecution(String taskId, long actorId) {
        Actor actor = requireActor(actorId);
        Map<String, Object> task = findTask(taskId, false);
        fieldwork.read(actor, "field_task", task);
        return executionContext(taskId, task);
    }

    @Override @Transactional
    public TaskExecutionContext lockTaskForFlightRecording(String taskId, long actorId) {
        Actor actor = requireActor(actorId);
        Map<String, Object> task = findTask(taskId, true);
        requireRunningAssignee(actor, taskId, task);
        if (!"DRONE".equals(task.get("method"))) throw new FieldworkException(409, "只有无人机任务可以记录架次");
        return executionContext(taskId, task);
    }

    @Override @Transactional
    public TaskExecutionContext lockTaskForPositionRecording(String taskId, long actorId) {
        Actor actor = requireActor(actorId);
        Map<String, Object> task = findTask(taskId, true);
        requireRunningAssignee(actor, taskId, task);
        return executionContext(taskId, task);
    }

    @Override @Transactional
    public TaskExecutionContext lockTaskForExceptionSubmission(String taskId, long actorId) {
        Actor actor = requireActor(actorId);
        Map<String, Object> task = findTask(taskId, true);
        requireRunningAssignee(actor, taskId, task);
        return executionContext(taskId, task);
    }

    @Override @Transactional
    public TaskExecutionContext requireCanReviewExceptions(String taskId, long actorId) {
        Actor actor = requireActor(actorId);
        Map<String, Object> task = findTask(taskId, true);
        fieldwork.manage(actor, "field_task", task);
        return executionContext(taskId, task);
    }

    @Override @Transactional
    public TaskExecutionContext lockTaskForSubmission(String taskId, long actorId) {
        Actor actor = requireActor(actorId);
        Map<String, Object> task = findTask(taskId, true);
        fieldwork.read(actor, "field_task", task);
        // 退回补正后允许再次提交：状态可能是“需补正”。
        if (!"RUNNING".equals(task.get("status")) && !"NEEDS_CORRECTION".equals(task.get("status"))) {
            throw new FieldworkException(409, "只有执行中或需补正的任务可以提交成果");
        }
        requireAcceptedAssignee(actor, taskId);
        return executionContext(taskId, task);
    }

    @Override @Transactional
    public TaskExecutionContext lockTaskForAcceptance(String taskId, long actorId) {
        Actor actor = requireActor(actorId);
        Map<String, Object> task = findTask(taskId, true);
        fieldwork.manage(actor, "field_task", task);
        if (!"PENDING_REVIEW".equals(task.get("status")) && !"RUNNING".equals(task.get("status"))) {
            throw new FieldworkException(409, "只有待验收或点位执行中的任务可以验收");
        }
        return executionContext(taskId, task);
    }

    @Override
    public void transitionTask(String taskId, String nextStatus, String reason) {
        tasks.transition(Long.parseLong(taskId), nextStatus, reason);
    }

    @Override
    public List<Long> taskParticipantUserIds(String taskId) {
        long id = Long.parseLong(taskId);
        Map<String, Object> task = findTask(taskId, false);
        List<Long> userIds = new java.util.ArrayList<>();
        if (task.get("leader_id") != null) userIds.add(Long.parseLong(String.valueOf(task.get("leader_id"))));
        for (var row : mapper.select("task_assignee", "task_id=#{args.id}", Map.of("id", id), 1000, 0)) {
            Object userId = row.get("user_id");
            if (userId != null) userIds.add(Long.parseLong(String.valueOf(userId)));
        }
        return userIds.stream().distinct().toList();
    }

    private TaskPlanningContext planningContext(Actor actor, long taskId) {
        Map<String, Object> context = tasks.getPlanningContext(actor, taskId);
        @SuppressWarnings("unchecked") Map<String, Object> task = (Map<String, Object>) context.get("task");
        @SuppressWarnings("unchecked") Map<String, Object> workArea = (Map<String, Object>) context.get("workArea");
        @SuppressWarnings("unchecked") List<Map<String, Object>> assignees = (List<Map<String, Object>>) context.get("assignees");
        JsonNode boundary = json.valueToTree(workArea.get("boundary"));
        List<String> authorized = assignees.stream().map(row -> String.valueOf(row.get("userId"))).toList();
        return new TaskPlanningContext(String.valueOf(task.get("id")), text(task.get("taskNo")),
                text(task.get("method")), date(task.get("startsAt")), date(task.get("endsAt")),
                String.valueOf(context.get("organizationId")), text(task.get("projectId")),
                text(task.get("workAreaId")), text(task.get("subareaId")), integer(workArea.get("boundaryVersion")),
                boundary, authorized, text(task.get("status")), text(task.get("currentPlanId")));
    }

    private TaskExecutionContext executionContext(String taskId, Map<String, Object> task) {
        return new TaskExecutionContext(taskId, text(task.get("method")),
                text(task.get("status")), text(task.get("current_plan_id")));
    }

    private void requireRunningAssignee(Actor actor, String taskId, Map<String, Object> task) {
        fieldwork.read(actor, "field_task", task);
        if (!"RUNNING".equals(task.get("status"))) throw new FieldworkException(409, "只有执行中的任务可以记录现场数据");
        requireAcceptedAssignee(actor, taskId);
    }

    private void requireAcceptedAssignee(Actor actor, String taskId) {
        if (actor.admin()) return;
        long count = mapper.count("task_assignee",
                "task_id=#{args.task} AND user_id=#{args.user} AND accept_status='ACCEPTED'",
                Map.of("task", Long.parseLong(taskId), "user", actor.id()));
        if (count == 0) throw new FieldworkException(403, "当前账号不是已接收任务的执行人员");
    }

    private Actor requireActor(long expectedId) {
        Actor actor = actor();
        if (actor.id() != expectedId) throw new FieldworkException(403, "执行身份与当前登录用户不一致");
        return actor;
    }

    private Actor actor() {
        var attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servlet)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录");
        }
        HttpServletRequest request = servlet.getRequest();
        return identity.current(request.getSession(false));
    }

    private Map<String, Object> findTask(String taskId, boolean lock) {
        long id;
        try { id = Long.parseLong(taskId); }
        catch (RuntimeException badId) { throw new FieldworkException(400, "任务编号无效"); }
        Map<String, Object> task;
        if (lock) task = mapper.lockTask(id);
        else {
            List<Map<String, Object>> rows = mapper.select("field_task",
                    "id=#{args.id} AND deleted_at IS NULL", Map.of("id", id), 1, 0);
            task = rows.isEmpty() ? null : rows.get(0);
        }
        if (task == null || task.get("deleted_at") != null) throw new FieldworkException(404, "任务不存在或已删除");
        return task;
    }

    private String text(Object value) { return value == null ? null : value.toString(); }
    private Integer integer(Object value) { return value == null ? null : ((Number) value).intValue(); }
    private OffsetDateTime date(Object value) { return value == null ? null : OffsetDateTime.parse(value.toString()); }
}
