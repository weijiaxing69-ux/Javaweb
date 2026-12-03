package cn.edu.bjfu.senzhi.modules.execution.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import cn.edu.bjfu.senzhi.modules.execution.dto.PublishPlanRequest;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanDraftRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteRecord;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.mapper.PlanDraftMapper;
import cn.edu.bjfu.senzhi.modules.execution.port.CurrentActorPort;
import cn.edu.bjfu.senzhi.modules.execution.port.PlanAccessPort;
import cn.edu.bjfu.senzhi.modules.execution.port.PlanPublicationPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskPlanningContext;
import cn.edu.bjfu.senzhi.modules.execution.validation.PlanPublicationSnapshots;
import cn.edu.bjfu.senzhi.modules.execution.validation.PlanReleaseValidator;
import cn.edu.bjfu.senzhi.modules.execution.vo.PlanVersionView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("local")
public class PlanPublicationService {
    private static final ZoneId DATABASE_ZONE = ZoneId.of("Asia/Shanghai");

    private final PlanDraftMapper mapper;
    private final ObjectProvider<PlanAccessPort> accessPortProvider;
    private final ObjectProvider<CurrentActorPort> actorPortProvider;
    private final ObjectProvider<PlanPublicationPort> publicationPortProvider;
    private final PlanReleaseValidator releaseValidator;
    private final PlanDraftService draftService;
    private final ObjectMapper objectMapper;

    public PlanPublicationService(PlanDraftMapper mapper,
                                  ObjectProvider<PlanAccessPort> accessPortProvider,
                                  ObjectProvider<CurrentActorPort> actorPortProvider,
                                  ObjectProvider<PlanPublicationPort> publicationPortProvider,
                                  PlanReleaseValidator releaseValidator,
                                  PlanDraftService draftService,
                                  ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.accessPortProvider = accessPortProvider;
        this.actorPortProvider = actorPortProvider;
        this.publicationPortProvider = publicationPortProvider;
        this.releaseValidator = releaseValidator;
        this.draftService = draftService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PlanVersionView publish(String taskId, PublishPlanRequest request) {
        Long numericTaskId = parsePositiveId(taskId, "taskId");
        PlanAccessPort access = accessPortProvider.getIfAvailable();
        if (access == null) throw PlanDraftException.publicationIntegrationRequired();
        access.requireCanEditPlan(taskId);

        CurrentActorPort actorPort = actorPortProvider.getIfAvailable();
        PlanPublicationPort publicationPort = publicationPortProvider.getIfAvailable();
        if (actorPort == null || publicationPort == null) {
            throw PlanDraftException.publicationIntegrationRequired();
        }
        long actorId = actorPort.currentUserId();
        if (actorId <= 0) {
            throw new PlanDraftException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                    "请先登录后再发布计划。");
        }

        // The member 5 adapter acquires the task lock and returns trusted task, boundary and assignee data.
        TaskPlanningContext context = publicationPort.lockTaskForPlanPublication(taskId);
        if (context == null || !taskId.equals(context.taskId())) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "INVALID_TASK_CONTEXT",
                    "成员5返回的任务上下文与请求任务不一致。");
        }

        PlanDraftRecord draft = mapper.selectDraftByTaskId(numericTaskId);
        if (draft == null) throw PlanDraftException.notFound("当前任务没有可发布的计划草稿。");
        if (request.lockVersion() == null || !request.lockVersion().equals(draft.getLockVersion())) {
            throw PlanDraftException.conflict("计划草稿已被修改，请重新载入后再发布。");
        }

        List<PlanSiteRecord> sites = mapper.selectSitesByPlanId(draft.getId());
        PlanPublicationSnapshots snapshots = releaseValidator.validateAndCreateSnapshots(
                context, sites, readRequirements(draft.getRequirements()));
        LocalDateTime publishedAt = LocalDateTime.now(DATABASE_ZONE);
        int updated = mapper.publishDraft(numericTaskId, draft.getId(), request.lockVersion(), actorId,
                publishedAt, snapshots.areaSnapshot(), snapshots.taskSnapshot());
        if (updated != 1) {
            throw PlanDraftException.conflict("计划草稿已被修改或发布，请刷新后重试。");
        }

        // This adapter must use TaskService and join this transaction; a failure rolls back the plan update.
        publicationPort.bindPublishedPlan(taskId, String.valueOf(draft.getId()));
        PlanDraftRecord published = mapper.selectPublishedVersion(numericTaskId, draft.getId());
        if (published == null) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR",
                    "计划已发布但无法读取发布版本，事务已回滚。");
        }
        return draftService.toVersionView(published);
    }

    private Long parsePositiveId(String value, String field) {
        if (value == null || !value.matches("[1-9][0-9]{0,18}")) {
            throw PlanDraftException.badRequest(field + " 必须是正整数。");
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException exception) {
            throw PlanDraftException.badRequest(field + " 超出支持范围。");
        }
    }

    private JsonNode readRequirements(String value) {
        try {
            JsonNode requirements = objectMapper.readTree(value);
            if (requirements == null) throw new IllegalArgumentException("empty JSON");
            return requirements;
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR",
                    "数据库中的计划采集要求无法读取。");
        }
    }
}
