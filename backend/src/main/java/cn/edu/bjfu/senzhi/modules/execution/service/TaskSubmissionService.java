package cn.edu.bjfu.senzhi.modules.execution.service;

import cn.edu.bjfu.senzhi.common.notification.NotificationService;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.mapper.ExecutionMapper;
import cn.edu.bjfu.senzhi.modules.execution.port.CurrentActorPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionContext;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionPort;
import cn.edu.bjfu.senzhi.modules.execution.vo.FieldExecutionProgressView;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 成果提交与验收。
 * 作业人员在“进行中”状态提交成果，任务转“待验收”；
 * 单位管理者可以验收提交成果；地面任务没有提交成果时，也能按必到点核验结果直接完成。
 */
@Service
@Profile("local")
public class TaskSubmissionService {

    private final ObjectProvider<CurrentActorPort> actorPortProvider;
    private final ObjectProvider<TaskExecutionPort> taskPortProvider;
    private final ObjectProvider<NotificationService> notifications;
    private final ExecutionMapper executionMapper;
    private final FieldExecutionWorkflowService workflowService;
    private final ObjectMapper objectMapper;

    public TaskSubmissionService(ObjectProvider<CurrentActorPort> actorPortProvider,
                                 ObjectProvider<TaskExecutionPort> taskPortProvider,
                                 ObjectProvider<NotificationService> notifications,
                                 ExecutionMapper executionMapper,
                                 FieldExecutionWorkflowService workflowService,
                                 ObjectMapper objectMapper) {
        this.actorPortProvider = actorPortProvider;
        this.taskPortProvider = taskPortProvider;
        this.notifications = notifications;
        this.executionMapper = executionMapper;
        this.workflowService = workflowService;
        this.objectMapper = objectMapper;
    }

    private long actorId() {
        CurrentActorPort port = actorPortProvider.getIfAvailable();
        if (port == null) throw PlanDraftException.executionIntegrationRequired();
        long id = port.currentUserId();
        if (id <= 0) throw PlanDraftException.conflict("请先登录");
        return id;
    }

    private TaskExecutionPort taskPort() {
        TaskExecutionPort port = taskPortProvider.getIfAvailable();
        if (port == null) throw PlanDraftException.executionIntegrationRequired();
        return port;
    }

    private long parseId(String value, String field) {
        try {
            long id = Long.parseLong(value);
            if (id < 1) throw new NumberFormatException();
            return id;
        } catch (RuntimeException ex) {
            throw PlanDraftException.badRequest(field + " 必须是正整数");
        }
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw PlanDraftException.badRequest("数据序列化失败");
        }
    }

    /** 提交成果：锁定任务 → 取当前执行批次 → 记录结果快照 → 任务转待验收。 */
    @Transactional
    public Map<String, Object> submit(String taskId, String summary) {
        long actor = actorId();
        TaskExecutionPort port = taskPort();
        TaskExecutionContext context = port.lockTaskForSubmission(taskId, actor);
        long numericTaskId = parseId(taskId, "taskId");
        if (context.currentPlanId() == null) throw PlanDraftException.conflict("任务没有已发布的执行计划");
        Long planId = parseId(context.currentPlanId(), "currentPlanId");
        Long executionId = executionMapper.selectActiveExecutionId(numericTaskId, planId);
        if (executionId == null) throw PlanDraftException.conflict("请先开始执行任务，再提交成果");

        FieldExecutionProgressView progress = workflowService.getProgress(taskId);
        int submissionNo = executionMapper.countSubmissionsByExecution(executionId) + 1;
        String text = summary == null || summary.isBlank()
                ? "提交本次现场执行成果：必到点 " + progress.passedSiteCount() + "/" + progress.requiredSiteCount() + " 已核验。"
                : summary.trim();
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("planId", progress.planId());
        snapshot.put("executionId", progress.executionId());
        snapshot.put("requiredSiteCount", progress.requiredSiteCount());
        snapshot.put("passedSiteCount", progress.passedSiteCount());
        snapshot.put("sites", progress.sites());
        snapshot.put("submittedAt", OffsetDateTime.now(ZoneOffset.ofHours(8)).toString());

        executionMapper.insertSubmission(executionId, actor, submissionNo, text, json(snapshot), "PENDING");
        port.transitionTask(taskId, "PENDING_REVIEW", "提交现场成果，等待验收");
        notify(port, taskId, actor, "任务已提交成果，请验收：" + text);
        return executionMapper.latestSubmissionByTaskId(numericTaskId);
    }

    /** 验收提交成果，或在必到点全部通过时直接完成地面任务。 */
    @Transactional
    public Map<String, Object> accept(String taskId, String decision, String opinion) {
        long actor = actorId();
        TaskExecutionPort port = taskPort();
        TaskExecutionContext task = port.lockTaskForAcceptance(taskId, actor);
        long numericTaskId = parseId(taskId, "taskId");
        String normalized = decision == null ? "" : decision.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVE", "RETURN").contains(normalized)) {
            throw PlanDraftException.badRequest("验收结论只能是 APPROVE 或 RETURN");
        }
        String text = opinion == null ? "" : opinion.trim();
        if (text.isEmpty()) throw PlanDraftException.badRequest("请填写验收意见");

        Map<String, Object> latest = executionMapper.latestSubmissionByTaskId(numericTaskId);
        boolean directPointAcceptance = "RUNNING".equals(task.taskStatus());
        if (directPointAcceptance) {
            if (!"APPROVE".equals(normalized)) {
                throw PlanDraftException.conflict("没有成果提交时只能在必到点全部核验通过后直接完成任务");
            }
            if (!"GROUND".equals(task.executionMethod())) {
                throw PlanDraftException.conflict("无人机任务请先登记架次并提交现场总结后再验收");
            }

            FieldExecutionProgressView progress = workflowService.getProgress(taskId);
            if (progress.requiredSiteCount() == 0 || progress.passedSiteCount() < progress.requiredSiteCount()) {
                throw PlanDraftException.conflict("必到点尚未全部核验通过，暂不能验收完成");
            }
            boolean hasPendingException = workflowService.listExceptions(taskId).stream()
                    .anyMatch(item -> "PENDING".equals(item.status()));
            if (hasPendingException) throw PlanDraftException.conflict("请先处理完现场例外，再验收完成");

            if (task.currentPlanId() == null) throw PlanDraftException.conflict("任务没有已发布的执行计划");
            long planId = parseId(task.currentPlanId(), "currentPlanId");
            Long executionId = executionMapper.selectActiveExecutionId(numericTaskId, planId);
            if (executionId == null || !String.valueOf(executionId).equals(progress.executionId())) {
                throw PlanDraftException.conflict("没有找到当前活动执行记录，请刷新后重试");
            }
            int existingSubmissions = executionMapper.countSubmissionsByExecution(executionId);
            if (existingSubmissions > 0) {
                throw PlanDraftException.conflict("本次执行已有成果记录，请在成果提交历史中验收最新记录");
            }
            Long submittedBy = executionMapper.selectExecutionStartedBy(executionId);
            if (submittedBy == null) throw PlanDraftException.conflict("没有找到本次执行人员记录");

            int submissionNo = existingSubmissions + 1;
            String summary = "必到点已全部核验通过；验收人员直接确认任务完成（无需提交媒体）。";
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("planId", progress.planId());
            snapshot.put("executionId", progress.executionId());
            snapshot.put("requiredSiteCount", progress.requiredSiteCount());
            snapshot.put("passedSiteCount", progress.passedSiteCount());
            snapshot.put("sites", progress.sites());
            snapshot.put("acceptanceMode", "DIRECT_POINT_CHECK");
            snapshot.put("submittedAt", OffsetDateTime.now(ZoneOffset.ofHours(8)).toString());
            executionMapper.insertSubmission(executionId, submittedBy, submissionNo, summary, json(snapshot), "PENDING");
            latest = executionMapper.latestSubmissionByTaskId(numericTaskId);
        } else if (!"PENDING_REVIEW".equals(task.taskStatus())) {
            throw PlanDraftException.conflict("任务当前状态不允许验收");
        }

        if (latest == null) throw PlanDraftException.conflict("没有可验收的成果提交");
        if (!"PENDING".equals(String.valueOf(latest.get("status")))) {
            throw PlanDraftException.conflict("该成果已经验收过");
        }

        Long submissionId = ((Number) latest.get("id")).longValue();
        Map<String, Object> check = new LinkedHashMap<>();
        check.put("submissionId", submissionId);
        check.put("submissionNo", latest.get("submissionNo"));
        check.put("decision", normalized);
        check.put("acceptanceMode", directPointAcceptance ? "DIRECT_POINT_CHECK" : "SUBMITTED_RESULT");
        check.put("reviewedAt", OffsetDateTime.now(ZoneOffset.ofHours(8)).toString());
        String checkSnapshot = json(check);
        executionMapper.insertAcceptance(submissionId, actor, normalized, text, checkSnapshot);
        executionMapper.updateSubmissionStatus(submissionId, "APPROVE".equals(normalized) ? "APPROVED" : "RETURNED");

        if ("APPROVE".equals(normalized)) {
            Object executionId = latest.get("executionId");
            if (executionId != null) executionMapper.closeExecution(((Number) executionId).longValue(), text);
            port.transitionTask(taskId, "COMPLETED", text);
            notify(port, taskId, actor, "任务验收通过：" + text);
        } else {
            port.transitionTask(taskId, "NEEDS_CORRECTION", text);
            notify(port, taskId, actor, "任务被退回补正：" + text);
        }
        return executionMapper.latestAcceptanceByTaskId(numericTaskId);
    }

    public List<Map<String, Object>> submissions(String taskId) {
        taskPort().requireCanReadExecution(taskId, actorId());
        return executionMapper.selectSubmissionsByTaskId(parseId(taskId, "taskId"));
    }

    public Map<String, Object> acceptance(String taskId) {
        taskPort().requireCanReadExecution(taskId, actorId());
        return executionMapper.latestAcceptanceByTaskId(parseId(taskId, "taskId"));
    }

    private void notify(TaskExecutionPort port, String taskId, long actor, String content) {
        NotificationService service = notifications.getIfAvailable();
        if (service == null) return;
        long numericTaskId = parseId(taskId, "taskId");
        for (long recipient : port.taskParticipantUserIds(taskId)) {
            if (recipient == actor) continue;
            service.send(recipient, "TASK_SUBMISSION", "FIELD_TASK", numericTaskId, content);
        }
    }
}
