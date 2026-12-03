package cn.edu.bjfu.senzhi.modules.execution.service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import cn.edu.bjfu.senzhi.modules.execution.dto.PlanSiteDraftRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.SavePlanDraftRequest;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanDraftRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteType;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanStatus;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.mapper.PlanDraftMapper;
import cn.edu.bjfu.senzhi.modules.execution.port.PlanAccessPort;
import cn.edu.bjfu.senzhi.modules.execution.vo.PlanDraftView;
import cn.edu.bjfu.senzhi.modules.execution.vo.PlanSiteView;
import cn.edu.bjfu.senzhi.modules.execution.vo.PlanVersionView;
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
public class PlanDraftService {
    private static final ZoneId DATABASE_ZONE = ZoneId.of("Asia/Shanghai");

    private final PlanDraftMapper mapper;
    private final ObjectProvider<PlanAccessPort> accessPortProvider;
    private final ObjectMapper objectMapper;

    public PlanDraftService(PlanDraftMapper mapper,
                            ObjectProvider<PlanAccessPort> accessPortProvider,
                            ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.accessPortProvider = accessPortProvider;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public PlanDraftView getDraft(String taskId) {
        Long numericTaskId = parseTaskId(taskId);
        requireAccess(PlanAccessPort::requireCanReadPlan, taskId);
        PlanDraftRecord draft = mapper.selectDraftByTaskId(numericTaskId);
        return draft == null ? PlanDraftView.empty(taskId) : toView(draft);
    }

    @Transactional(readOnly = true)
    public PlanVersionView getPublishedVersion(String taskId, String planId) {
        Long numericTaskId = parseTaskId(taskId);
        Long numericPlanId = parseId(planId, "planId");
        requireAccess(PlanAccessPort::requireCanReadPlan, taskId);
        PlanDraftRecord version = mapper.selectPublishedVersion(numericTaskId, numericPlanId);
        if (version == null) throw PlanDraftException.notFound("未找到该任务的已发布计划版本。");
        return toVersionView(version);
    }

    @Transactional(readOnly = true)
    public List<PlanVersionView> getPublishedVersions(String taskId) {
        Long numericTaskId = parseTaskId(taskId);
        requireAccess(PlanAccessPort::requireCanReadPlan, taskId);
        List<PlanDraftRecord> versions = mapper.selectPublishedVersions(numericTaskId);
        return versions.stream().map(this::toVersionView).toList();
    }

    @Transactional
    public PlanDraftView saveDraft(String taskId, SavePlanDraftRequest request) {
        Long numericTaskId = parseTaskId(taskId);
        requireAccess(PlanAccessPort::requireCanEditPlan, taskId);

        PlanDraftRecord current = mapper.selectDraftByTaskId(numericTaskId);
        if (current == null) {
            if (request.lockVersion() != 0) {
                throw PlanDraftException.conflict("当前任务没有草稿，请刷新后再保存。");
            }
            return insertFirstDraft(taskId, numericTaskId, request);
        }

        if (!PlanStatus.DRAFT.name().equals(current.getStatus())) {
            throw PlanDraftException.conflict("已发布计划不可修改，请创建新的草稿版本。");
        }
        if (!request.lockVersion().equals(current.getLockVersion())) {
            throw PlanDraftException.conflict("计划草稿已被其他人修改，请重新载入后再保存。");
        }
        if (current.getLockVersion() == Integer.MAX_VALUE) {
            throw PlanDraftException.conflict("草稿版本号已达到上限，请联系项目维护者。");
        }

        String areaSnapshot = toJson(request.areaSnapshot());
        String requirements = toJson(request.requirements());
        String taskSnapshot = toJson(request.taskSnapshot());
        int updated = mapper.updateDraftContent(current.getId(), current.getLockVersion(),
                areaSnapshot, requirements, taskSnapshot);
        if (updated != 1) {
            throw PlanDraftException.conflict("计划草稿已被其他人修改，请重新载入后再保存。");
        }

        mapper.deleteDraftSites(current.getId());
        insertSites(current.getId(), request.sites());
        return toView(requireDraft(current.getId()));
    }

    private PlanDraftView insertFirstDraft(String taskId, Long numericTaskId,
                                           SavePlanDraftRequest request) {
        int versionNo = mapper.selectNextVersionNo(numericTaskId);
        PlanDraftRecord draft = new PlanDraftRecord();
        draft.setTaskId(numericTaskId);
        draft.setStatus(PlanStatus.DRAFT.name());
        draft.setLockVersion(1);
        draft.setVersionNo(versionNo);
        draft.setAreaSnapshot(toJson(request.areaSnapshot()));
        draft.setRequirements(toJson(request.requirements()));
        draft.setTaskSnapshot(toJson(request.taskSnapshot()));
        try {
            mapper.insertDraft(draft);
        } catch (DuplicateKeyException exception) {
            throw PlanDraftException.conflict("草稿或计划版本已由其他请求创建，请重新载入。");
        }
        if (draft.getId() == null) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR",
                    "草稿已写入但未取得计划编号。");
        }
        insertSites(draft.getId(), request.sites());
        return toView(requireDraft(draft.getId()));
    }

    private void insertSites(Long planId, List<PlanSiteDraftRequest> sites) {
        List<PlanSiteDraftRequest> safeSites = sites == null ? List.of() : sites;
        for (PlanSiteDraftRequest site : safeSites) {
            PlanSiteRecord row = new PlanSiteRecord();
            row.setPlanId(planId);
            row.setCode(site.code());
            row.setName(site.name());
            row.setSiteType(site.siteType().name());
            row.setOrderNo(site.orderNo());
            row.setGeometryJson(toJson(site.geometry()));
            row.setMustVisit(site.mustVisit());
            row.setArrivalRadiusM(site.arrivalRadiusM());
            row.setMaxAccuracyM(site.maxAccuracyM());
            row.setMinPhotos(site.minPhotos());
            row.setMinAudio(site.minAudio());
            row.setInstructions(site.instructions());
            try {
                mapper.insertSite(row);
            } catch (DuplicateKeyException exception) {
                throw PlanDraftException.conflict("计划点编号重复，请修改后重试。");
            }
        }
    }

    private PlanDraftRecord requireDraft(Long planId) {
        PlanDraftRecord draft = mapper.selectDraftById(planId);
        if (draft == null) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR",
                    "保存成功后未能重新读取草稿。");
        }
        return draft;
    }

    private PlanDraftView toView(PlanDraftRecord draft) {
        List<PlanSiteRecord> rows = mapper.selectSitesByPlanId(draft.getId());
        List<PlanSiteView> sites = new ArrayList<>(rows.size());
        for (PlanSiteRecord row : rows) {
            sites.add(new PlanSiteView(String.valueOf(row.getId()), row.getCode(), row.getName(),
                    PlanSiteType.valueOf(row.getSiteType()),
                    row.getOrderNo(), readJson(row.getGeometryJson()), row.getMustVisit(),
                    row.getArrivalRadiusM(), row.getMaxAccuracyM(), row.getMinPhotos(),
                    row.getMinAudio(), row.getInstructions()));
        }
        OffsetDateTime updatedAt = draft.getUpdatedAt() == null ? null
                : draft.getUpdatedAt().atZone(DATABASE_ZONE).toOffsetDateTime();
        return new PlanDraftView(String.valueOf(draft.getTaskId()), String.valueOf(draft.getId()),
                draft.getVersionNo(), draft.getLockVersion(), PlanStatus.valueOf(draft.getStatus()),
                readJson(draft.getAreaSnapshot()), readJson(draft.getRequirements()),
                readJson(draft.getTaskSnapshot()), sites, updatedAt);
    }

    PlanVersionView toVersionView(PlanDraftRecord version) {
        if (!PlanStatus.PUBLISHED.name().equals(version.getStatus())
                || version.getPublishedBy() == null || version.getPublishedAt() == null) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR",
                    "计划版本缺少发布信息。");
        }
        List<PlanSiteRecord> rows = mapper.selectSitesByPlanId(version.getId());
        List<PlanSiteView> sites = new ArrayList<>(rows.size());
        for (PlanSiteRecord row : rows) {
            sites.add(new PlanSiteView(String.valueOf(row.getId()), row.getCode(), row.getName(),
                    PlanSiteType.valueOf(row.getSiteType()), row.getOrderNo(), readJson(row.getGeometryJson()),
                    row.getMustVisit(), row.getArrivalRadiusM(), row.getMaxAccuracyM(),
                    row.getMinPhotos(), row.getMinAudio(), row.getInstructions()));
        }
        return new PlanVersionView(String.valueOf(version.getTaskId()), String.valueOf(version.getId()),
                version.getVersionNo(), version.getLockVersion(), PlanStatus.PUBLISHED,
                readJson(version.getAreaSnapshot()), readJson(version.getRequirements()),
                readJson(version.getTaskSnapshot()), sites, String.valueOf(version.getPublishedBy()),
                version.getPublishedAt().atZone(DATABASE_ZONE).toOffsetDateTime());
    }

    private void requireAccess(BiConsumer<PlanAccessPort, String> check, String taskId) {
        PlanAccessPort access = accessPortProvider.getIfAvailable();
        if (access == null) throw PlanDraftException.integrationRequired();
        check.accept(access, taskId);
    }

    private Long parseTaskId(String taskId) {
        return parseId(taskId, "taskId");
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

    private String toJson(JsonNode value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new PlanDraftException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST",
                    "计划内容无法转换为 JSON。");
        }
    }

    private JsonNode readJson(String value) {
        try {
            return objectMapper.readTree(value);
        } catch (JsonProcessingException exception) {
            throw new PlanDraftException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR",
                    "数据库中的计划 JSON 无法读取。");
        }
    }
}
