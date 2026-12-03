package cn.edu.bjfu.senzhi.modules.execution.service;

import java.time.LocalDateTime;
import java.time.ZoneId;

import cn.edu.bjfu.senzhi.modules.execution.entity.FieldExecutionRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanDraftRecord;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.mapper.ExecutionMapper;
import cn.edu.bjfu.senzhi.modules.execution.mapper.PlanDraftMapper;
import cn.edu.bjfu.senzhi.modules.execution.port.CurrentActorPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionContext;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionPort;
import cn.edu.bjfu.senzhi.modules.execution.vo.FieldExecutionView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("local")
public class FieldExecutionService {
    private static final ZoneId DATABASE_ZONE = ZoneId.of("Asia/Shanghai");

    private final ObjectProvider<CurrentActorPort> actorPortProvider;
    private final ObjectProvider<TaskExecutionPort> taskExecutionPortProvider;
    private final ExecutionMapper executionMapper;
    private final PlanDraftMapper planDraftMapper;
    private final ObjectMapper objectMapper;

    public FieldExecutionService(ObjectProvider<CurrentActorPort> actorPortProvider,
                                 ObjectProvider<TaskExecutionPort> taskExecutionPortProvider,
                                 ExecutionMapper executionMapper,
                                 PlanDraftMapper planDraftMapper,
                                 ObjectMapper objectMapper) {
        this.actorPortProvider = actorPortProvider;
        this.taskExecutionPortProvider = taskExecutionPortProvider;
        this.executionMapper = executionMapper;
        this.planDraftMapper = planDraftMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public FieldExecutionView start(String taskId) {
        Long numericTaskId = parseId(taskId, "taskId");
        CurrentActorPort actorPort = actorPortProvider.getIfAvailable();
        TaskExecutionPort taskPort = taskExecutionPortProvider.getIfAvailable();
        if (actorPort == null || taskPort == null) throw PlanDraftException.executionIntegrationRequired();
        long actorId = actorPort.currentUserId();
        if (actorId <= 0) throw unauthenticated();

        TaskExecutionContext context = taskPort.lockTaskForStart(taskId, actorId);
        validateContext(taskId, context);
        if (!"PENDING_START".equals(context.taskStatus())) {
            throw PlanDraftException.conflict("任务当前状态不允许开始执行。");
        }
        Long planId = parseId(context.currentPlanId(), "currentPlanId");
        PlanDraftRecord publishedPlan = planDraftMapper.selectPublishedVersion(numericTaskId, planId);
        if (publishedPlan == null) throw PlanDraftException.conflict("任务没有可执行的已发布计划。");
        validatePlanMethod(publishedPlan, context.executionMethod());

        FieldExecutionRecord execution = new FieldExecutionRecord();
        execution.setTaskId(numericTaskId);
        execution.setPlanId(planId);
        execution.setStartedBy(actorId);
        execution.setStartedAt(LocalDateTime.now(DATABASE_ZONE));
        try {
            executionMapper.insertExecution(execution);
        } catch (DuplicateKeyException exception) {
            throw PlanDraftException.conflict("当前计划版本已存在执行记录，不能重复开始。");
        }
        if (execution.getId() == null) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR",
                    "创建执行记录后未取得执行编号。");
        }

        // TaskService must join this transaction; any failed transition rolls back field_execution.
        taskPort.transitionTaskToRunning(taskId, String.valueOf(planId));
        return new FieldExecutionView(taskId, String.valueOf(execution.getId()), String.valueOf(planId),
                String.valueOf(actorId), execution.getStartedAt().atZone(DATABASE_ZONE).toOffsetDateTime());
    }

    private void validateContext(String taskId, TaskExecutionContext context) {
        if (context == null || !taskId.equals(context.taskId())) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "INVALID_TASK_CONTEXT",
                    "成员5返回的执行任务上下文与请求不一致。");
        }
        if (!"GROUND".equals(context.executionMethod()) && !"DRONE".equals(context.executionMethod())) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "INVALID_TASK_CONTEXT",
                    "成员5返回的任务执行方式无效。");
        }
    }

    private void validatePlanMethod(PlanDraftRecord plan, String taskMethod) {
        if ("GROUND".equals(taskMethod)) return;
        try {
            JsonNode requirements = objectMapper.readTree(plan.getRequirements());
            JsonNode drone = requirements == null ? null : requirements.get("drone");
            if (drone == null || !drone.path("enabled").asBoolean(false)) {
                throw PlanDraftException.conflict("无人机任务的已发布计划未启用无人机巡查。");
            }
        } catch (JsonProcessingException exception) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR",
                    "已发布计划中的无人机要求无法读取。");
        }
    }

    private Long parseId(String value, String field) {
        if (value == null || !value.matches("[1-9][0-9]{0,18}")) {
            throw PlanDraftException.badRequest(field + " 必须是正整数。");
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException exception) {
            throw PlanDraftException.badRequest(field + " 超出支持范围。");
        }
    }

    private PlanDraftException unauthenticated() {
        return new PlanDraftException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "请先登录后再开始执行。");
    }
}
