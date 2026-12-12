package cn.edu.bjfu.senzhi.modules.recognition.service;
import cn.edu.bjfu.senzhi.modules.recognition.criteria.SampleCriteria;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.modules.recognition.dto.BatchIdsRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.CreateSampleRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.SampleQuery;
import cn.edu.bjfu.senzhi.modules.recognition.dto.UpdateSampleRequest;
import cn.edu.bjfu.senzhi.modules.recognition.entity.FileRecord;
import cn.edu.bjfu.senzhi.modules.recognition.entity.SpeciesSample;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.FileRecordMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.SpeciesSampleMapper;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import cn.edu.bjfu.senzhi.modules.recognition.support.IdParser;
import cn.edu.bjfu.senzhi.modules.recognition.vo.BatchDeleteResult;
import cn.edu.bjfu.senzhi.modules.recognition.vo.SampleVO;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(prefix = "senzhi.recognition", name = "enabled", havingValue = "true")
public class SampleService {

    private static final Set<String> VISIBILITIES = Set.of("PRIVATE", "ORG", "PUBLIC");
    private static final Set<String> MEDIA_TYPES = Set.of("IMAGE", "AUDIO");
    private static final Set<String> REVIEW_STATUSES = Set.of("PENDING", "APPROVED", "RETURNED");

    private final FileRecordMapper fileRecordMapper;
    private final SpeciesSampleMapper sampleMapper;

    public SampleService(FileRecordMapper fileRecordMapper, SpeciesSampleMapper sampleMapper) {
        this.fileRecordMapper = fileRecordMapper;
        this.sampleMapper = sampleMapper;
    }

    @Transactional
    public SampleVO create(CreateSampleRequest request, CurrentUser user) {
        long fileId = IdParser.require(request.fileId(), "fileId");
        FileRecord file = fileRecordMapper.findById(fileId);
        if (file == null || file.getDeletedAt() != null) {
            throw notFound();
        }
        if (!user.isOwner(file.getUploadedBy())) {
            throw forbidden();
        }
        if (sampleMapper.findByContentSha256(file.getSha256()) != null) {
            throw duplicate();
        }

        SpeciesSample sample = new SpeciesSample();
        sample.setFileId(fileId);
        sample.setContentSha256(file.getSha256());
        sample.setSpeciesId(IdParser.optional(request.speciesId(), "speciesId"));
        sample.setMediaType(file.getMimeType().startsWith("image/") ? "IMAGE" : "AUDIO");
        sample.setOrganizationId(user.organizationId());
        sample.setWorkAreaId(IdParser.optional(request.workAreaId(), "workAreaId"));
        sample.setCreatedBy(user.userId());
        sample.setCollectedAt(parseDateTime(request.collectedAt(), "collectedAt"));
        sample.setReviewStatus("PENDING");
        sample.setVisibility(visibility(request.visibility()));
        sample.setCreatedAt(LocalDateTime.now());
        try {
            sampleMapper.insert(sample);
        } catch (DataIntegrityViolationException exception) {
            throw duplicate();
        }
        return toVO(sample, speciesName(sample.getSpeciesId()));
    }

    public PageResult<SampleVO> list(SampleQuery query, CurrentUser user) {
        int page = positiveInt(query.getPage(), 1, 1, Integer.MAX_VALUE);
        int pageSize = positiveInt(query.getPageSize(), 20, 1, 100);
        SampleCriteria criteria = new SampleCriteria(
                user.userId(),
                user.organizationId(),
                IdParser.optional(query.getSpeciesId(), "speciesId"),
                media(query.getMediaType()),
                reviewStatus(query.getReviewStatus()),
                Boolean.parseBoolean(query.getUnidentifiedOnly()),
                Boolean.parseBoolean(query.getOrganizationOnly()),
                (page - 1) * pageSize);
        List<SpeciesSample> pageItems = sampleMapper.findPage(criteria, pageSize);
        Map<Long, String> names = speciesNames(pageItems.stream().map(SpeciesSample::getSpeciesId).toList());
        List<SampleVO> items = pageItems.stream()
                .map(sample -> toVO(sample, sample.getSpeciesId() == null ? null : names.get(sample.getSpeciesId())))
                .toList();
        return new PageResult<>(items, sampleMapper.count(criteria), page, pageSize);
    }

    public SampleVO get(long sampleId, CurrentUser user) {
        SpeciesSample sample = requireVisible(sampleId, user);
        return toVO(sample, speciesName(sample.getSpeciesId()));
    }

    @Transactional
    public SampleVO update(long sampleId, UpdateSampleRequest request, CurrentUser user) {
        SpeciesSample sample = requireOwned(sampleId, user);
        if (!Set.of("PENDING", "RETURNED").contains(sample.getReviewStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "SAMPLE_LOCKED", "已审核样本不能修改");
        }
        sample.setSpeciesId(IdParser.optional(request.speciesId(), "speciesId"));
        sample.setCollectedAt(parseDateTime(request.collectedAt(), "collectedAt"));
        sample.setWorkAreaId(IdParser.optional(request.workAreaId(), "workAreaId"));
        sample.setVisibility(visibility(request.visibility()));
        if (sampleMapper.update(sample) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "SAMPLE_STATE_CONFLICT", "样本状态已变化，请刷新后重试");
        }
        return toVO(sample, speciesName(sample.getSpeciesId()));
    }

    @Transactional
    public void delete(long sampleId, CurrentUser user) {
        deleteOwned(sampleId, user);
    }

    @Transactional
    public BatchDeleteResult batchDelete(BatchIdsRequest request, CurrentUser user) {
        int successCount = 0;
        List<BatchDeleteResult.Failure> failures = new ArrayList<>();
        for (String rawId : request.ids()) {
            try {
                long sampleId = IdParser.require(rawId, "sampleId");
                deleteOwned(sampleId, user);
                successCount++;
            } catch (ApiException exception) {
                failures.add(new BatchDeleteResult.Failure(rawId, exception.getCode(), exception.getMessage()));
            }
        }
        return new BatchDeleteResult(successCount, failures);
    }

    private void deleteOwned(long sampleId, CurrentUser user) {
        requireOwned(sampleId, user);
        if (sampleMapper.countObservationLinks(sampleId) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "SAMPLE_IN_USE", "样本已关联观察，不能删除");
        }
        if (sampleMapper.softDelete(sampleId) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "SAMPLE_STATE_CONFLICT", "样本状态已变化");
        }
    }

    private SpeciesSample requireVisible(long sampleId, CurrentUser user) {
        SpeciesSample sample = sampleMapper.findById(sampleId);
        if (sample == null || sample.getDeletedAt() != null) {
            throw notFound();
        }
        boolean owner = user.isOwner(sample.getCreatedBy());
        boolean publicApproved = "PUBLIC".equals(sample.getVisibility()) && "APPROVED".equals(sample.getReviewStatus());
        boolean sameOrganization = "ORG".equals(sample.getVisibility())
                && user.organizationId() != null
                && user.organizationId().equals(sample.getOrganizationId());
        if (!owner && !publicApproved && !sameOrganization) {
            throw forbidden();
        }
        return sample;
    }

    private SpeciesSample requireOwned(long sampleId, CurrentUser user) {
        SpeciesSample sample = sampleMapper.findById(sampleId);
        if (sample == null || sample.getDeletedAt() != null) {
            throw notFound();
        }
        if (!user.isOwner(sample.getCreatedBy())) {
            throw forbidden();
        }
        return sample;
    }

    private String visibility(String value) {
        String normalized = value == null || value.isBlank() ? "PRIVATE" : value.trim().toUpperCase();
        if (!VISIBILITIES.contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_VISIBILITY", "样本可见范围不合法");
        }
        return normalized;
    }

    private String media(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!MEDIA_TYPES.contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MEDIA_TYPE", "媒体类型不合法");
        }
        return normalized;
    }

    private String reviewStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!REVIEW_STATUSES.contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REVIEW_STATUS", "审核状态不合法");
        }
        return normalized;
    }

    private LocalDateTime parseDateTime(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_TIME", field + " 格式不正确");
        }
    }

    private int positiveInt(String raw, int defaultValue, int min, int max) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(raw)));
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE", "分页参数不合法");
        }
    }

    /** 单条查询物种中文名；物种已删除或未鉴定时返回 null，前端显示“待鉴定”。 */
    private String speciesName(Long speciesId) {
        if (speciesId == null) {
            return null;
        }
        return speciesNames(List.of(speciesId)).get(speciesId);
    }

    private Map<Long, String> speciesNames(List<Long> speciesIds) {
        List<Long> ids = speciesIds.stream().filter(id -> id != null).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> names = new HashMap<>();
        for (Map<String, Object> row : sampleMapper.findSpeciesNames(ids)) {
            Object id = row.get("id");
            Object name = row.get("nameZh");
            if (id != null && name != null) {
                names.put(((Number) id).longValue(), name.toString());
            }
        }
        return names;
    }

    private SampleVO toVO(SpeciesSample sample, String speciesName) {
        return new SampleVO(
                Long.toString(sample.getId()),
                Long.toString(sample.getFileId()),
                sample.getMediaType(),
                sample.getSpeciesId() == null ? null : Long.toString(sample.getSpeciesId()),
                speciesName,
                sample.getWorkAreaId() == null ? null : Long.toString(sample.getWorkAreaId()),
                sample.getReviewStatus(),
                sample.getVisibility(),
                sample.getCollectedAt(),
                sample.getCreatedAt(),
                "/api/recognition/files/" + sample.getFileId() + "/content");
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "SAMPLE_NOT_FOUND", "样本不存在");
    }

    private ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权访问该样本");
    }

    private ApiException duplicate() {
        return new ApiException(HttpStatus.CONFLICT, "DUPLICATE_SAMPLE", "该媒体内容已经创建过样本");
    }
}
