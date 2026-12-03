package cn.edu.bjfu.senzhi.modules.execution.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import cn.edu.bjfu.senzhi.modules.execution.dto.CreateFlightRecordRequest;
import cn.edu.bjfu.senzhi.modules.execution.entity.FlightRecordRecord;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.mapper.ExecutionMapper;
import cn.edu.bjfu.senzhi.modules.execution.port.CurrentActorPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionContext;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionPort;
import cn.edu.bjfu.senzhi.modules.execution.vo.FlightRecordView;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("local")
public class FlightRecordService {
    private static final ZoneId DATABASE_ZONE = ZoneId.of("Asia/Shanghai");

    private final ObjectProvider<CurrentActorPort> actorPortProvider;
    private final ObjectProvider<TaskExecutionPort> taskExecutionPortProvider;
    private final ExecutionMapper mapper;

    public FlightRecordService(ObjectProvider<CurrentActorPort> actorPortProvider,
                               ObjectProvider<TaskExecutionPort> taskExecutionPortProvider,
                               ExecutionMapper mapper) {
        this.actorPortProvider = actorPortProvider;
        this.taskExecutionPortProvider = taskExecutionPortProvider;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<FlightRecordView> list(String taskId) {
        Long numericTaskId = parseId(taskId, "taskId");
        ActorAndPort access = requireAccess();
        TaskExecutionContext context = access.taskPort().requireCanReadExecution(taskId, access.actorId());
        validateContext(taskId, context);
        return mapper.selectFlightsByTaskId(numericTaskId).stream().map(this::toView).toList();
    }

    @Transactional
    public FlightRecordView create(String taskId, CreateFlightRecordRequest request) {
        Long numericTaskId = parseId(taskId, "taskId");
        ActorAndPort access = requireAccess();
        TaskExecutionContext context = access.taskPort().lockTaskForFlightRecording(taskId, access.actorId());
        validateContext(taskId, context);
        if (!"DRONE".equals(context.executionMethod())) {
            throw PlanDraftException.conflict("无人机架次只能记录在无人机任务中。");
        }
        if (!"RUNNING".equals(context.taskStatus())) {
            throw PlanDraftException.conflict("只有执行中的任务可以新增无人机架次。");
        }
        Long planId = parseId(context.currentPlanId(), "currentPlanId");
        Long executionId = mapper.selectActiveExecutionId(numericTaskId, planId);
        if (executionId == null) throw PlanDraftException.conflict("任务尚未创建有效的执行批次。");
        if (request.endedAt().isBefore(request.startedAt())) {
            throw PlanDraftException.badRequest("架次结束时间不能早于开始时间。");
        }

        FlightRecordRecord record = new FlightRecordRecord();
        record.setTaskId(numericTaskId);
        record.setExecutionId(executionId);
        record.setOperatorId(access.actorId());
        record.setFlightNo(request.flightNo().trim());
        record.setStartedAt(request.startedAt());
        record.setEndedAt(request.endedAt());
        record.setDescription(request.description().trim());
        record.setExceptionNote(blankToNull(request.exceptionNote()));
        try {
            mapper.insertFlightRecord(record);
        } catch (DuplicateKeyException exception) {
            throw PlanDraftException.conflict("该执行批次下的架次编号已存在。");
        }
        if (record.getId() == null) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR",
                    "保存架次记录后未取得架次编号。");
        }
        return toView(record);
    }

    private ActorAndPort requireAccess() {
        CurrentActorPort actorPort = actorPortProvider.getIfAvailable();
        TaskExecutionPort taskPort = taskExecutionPortProvider.getIfAvailable();
        if (actorPort == null || taskPort == null) throw PlanDraftException.executionIntegrationRequired();
        long actorId = actorPort.currentUserId();
        if (actorId <= 0) throw new PlanDraftException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "请先登录。");
        return new ActorAndPort(actorId, taskPort);
    }

    private void validateContext(String taskId, TaskExecutionContext context) {
        if (context == null || !taskId.equals(context.taskId())) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "INVALID_TASK_CONTEXT",
                    "成员5返回的执行任务上下文与请求不一致。");
        }
    }

    private FlightRecordView toView(FlightRecordRecord record) {
        return new FlightRecordView(String.valueOf(record.getTaskId()), String.valueOf(record.getExecutionId()),
                String.valueOf(record.getId()), String.valueOf(record.getOperatorId()), record.getFlightNo(),
                toOffset(record.getStartedAt()), toOffset(record.getEndedAt()),
                record.getDescription(), record.getExceptionNote());
    }

    private java.time.OffsetDateTime toOffset(LocalDateTime value) {
        return value == null ? null : value.atZone(DATABASE_ZONE).toOffsetDateTime();
    }

    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }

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

    private record ActorAndPort(long actorId, TaskExecutionPort taskPort) { }
}
