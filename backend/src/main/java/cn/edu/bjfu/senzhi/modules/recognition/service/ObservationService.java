package cn.edu.bjfu.senzhi.modules.recognition.service;
import cn.edu.bjfu.senzhi.modules.recognition.criteria.ObservationCriteria;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.modules.recognition.dto.BatchIdsRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.CreateObservationRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.ObservationQuery;
import cn.edu.bjfu.senzhi.modules.recognition.dto.UpdateObservationRequest;
import cn.edu.bjfu.senzhi.modules.recognition.entity.Observation;
import cn.edu.bjfu.senzhi.modules.recognition.entity.SpeciesSample;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.ObservationMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.ObservationSampleMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.SpeciesSampleMapper;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import cn.edu.bjfu.senzhi.modules.recognition.support.IdParser;
import cn.edu.bjfu.senzhi.modules.recognition.vo.BatchDeleteResult;
import cn.edu.bjfu.senzhi.modules.recognition.vo.ObservationVO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(prefix = "senzhi.recognition", name = "enabled", havingValue = "true")
public class ObservationService {

    private static final Set<String> VISIBILITIES = Set.of("PRIVATE", "ORG", "PUBLIC");
    private static final Set<String> STATUSES = Set.of("DRAFT", "SUBMITTED", "RETURNED", "APPROVED");
    private static final Set<String> LOCATION_SOURCES = Set.of("GPS", "SYSTEM", "MAP", "MANUAL", "TEST");

    private final SpeciesSampleMapper sampleMapper;
    private final ObservationMapper observationMapper;
    private final ObservationSampleMapper observationSampleMapper;

    public ObservationService(
            SpeciesSampleMapper sampleMapper,
            ObservationMapper observationMapper,
            ObservationSampleMapper observationSampleMapper) {
        this.sampleMapper = sampleMapper;
        this.observationMapper = observationMapper;
        this.observationSampleMapper = observationSampleMapper;
    }

    @Transactional
    public ObservationVO create(CreateObservationRequest request, CurrentUser user) {
        List<Long> sampleIds = validateSampleIds(request.getSampleIds(), user);
        Observation observation = new Observation();
        applyRequest(observation, request);
        observation.setRecorderId(user.userId());
        observation.setOrganizationId(user.organizationId());
        observation.setStatus("DRAFT");
        observation.setCreatedAt(LocalDateTime.now());
        observationMapper.insert(observation);
        replaceSamples(observation.getId(), sampleIds);
        return toVO(observation, sampleIds, speciesName(observation.getSpeciesId()));
    }

    public PageResult<ObservationVO> list(ObservationQuery query, CurrentUser user) {
        int page = positiveInt(query.getPage(), 1, Integer.MAX_VALUE);
        int pageSize = positiveInt(query.getPageSize(), 20, 100);
        ObservationCriteria criteria = new ObservationCriteria(
                user.userId(),
                user.organizationId(),
                status(query.getStatus()),
                IdParser.optional(query.getSpeciesId(), "speciesId"),
                parseDateTime(query.getObservedFrom(), "observedFrom"),
                parseDateTime(query.getObservedTo(), "observedTo"),
                Boolean.parseBoolean(query.getOrganizationOnly()),
                (page - 1) * pageSize);
        List<Observation> pageItems = observationMapper.findPage(criteria, pageSize);
        Map<Long, String> names = speciesNames(pageItems.stream().map(Observation::getSpeciesId).toList());
        List<ObservationVO> items = pageItems.stream()
                .map(item -> toVO(item, observationSampleMapper.listSampleIds(item.getId()),
                        item.getSpeciesId() == null ? null : names.get(item.getSpeciesId())))
                .toList();
        return new PageResult<>(items, observationMapper.count(criteria), page, pageSize);
    }

    public ObservationVO get(long observationId, CurrentUser user) {
        Observation observation = requireVisible(observationId, user);
        return toVO(observation, observationSampleMapper.listSampleIds(observationId),
                speciesName(observation.getSpeciesId()));
    }

    @Transactional
    public ObservationVO update(long observationId, UpdateObservationRequest request, CurrentUser user) {
        Observation observation = requireOwned(observationId, user);
        requireEditable(observation);
        List<Long> sampleIds = validateSampleIds(request.getSampleIds(), user);
        applyRequest(observation, request);
        if (observationMapper.update(observation) == 0) {
            throw stateConflict();
        }
        replaceSamples(observationId, sampleIds);
        return toVO(observation, sampleIds, speciesName(observation.getSpeciesId()));
    }

    @Transactional
    public ObservationVO submit(long observationId, CurrentUser user) {
        Observation observation = requireOwned(observationId, user);
        requireEditable(observation);
        List<Long> sampleIds = observationSampleMapper.listSampleIds(observationId);
        boolean hasTextEvidence = hasText(observation.getProvisionalName()) || hasText(observation.getDescription());
        if (sampleIds.isEmpty() && !hasTextEvidence) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OBSERVATION_EVIDENCE_REQUIRED",
                    "请至少关联一个样本，或填写暂定名称/观察说明");
        }
        if (observationMapper.updateStatus(
                observationId, user.userId(), observation.getStatus(), "SUBMITTED") == 0) {
            throw stateConflict();
        }
        observation.setStatus("SUBMITTED");
        return toVO(observation, sampleIds, speciesName(observation.getSpeciesId()));
    }

    @Transactional
    public void delete(long observationId, CurrentUser user) {
        deleteOwned(observationId, user);
    }

    @Transactional
    public BatchDeleteResult batchDelete(BatchIdsRequest request, CurrentUser user) {
        int successCount = 0;
        List<BatchDeleteResult.Failure> failures = new ArrayList<>();
        for (String rawId : request.ids()) {
            try {
                deleteOwned(IdParser.require(rawId, "observationId"), user);
                successCount++;
            } catch (ApiException exception) {
                failures.add(new BatchDeleteResult.Failure(rawId, exception.getCode(), exception.getMessage()));
            }
        }
        return new BatchDeleteResult(successCount, failures);
    }

    private void deleteOwned(long observationId, CurrentUser user) {
        Observation observation = requireOwned(observationId, user);
        if (!Set.of("DRAFT", "RETURNED").contains(observation.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "OBSERVATION_LOCKED", "已提交观察不能直接删除");
        }
        if (observationMapper.softDelete(observationId, user.userId()) == 0) {
            throw stateConflict();
        }
    }

    private void applyRequest(Observation observation, CreateObservationRequest request) {
        observation.setSpeciesId(IdParser.optional(request.getSpeciesId(), "speciesId"));
        observation.setProvisionalName(trimToNull(request.getProvisionalName()));
        observation.setObservedAt(requireDateTime(request.getObservedAt(), "observedAt"));
        if (!hasText(request.getHabitat())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "HABITAT_REQUIRED", "生境不能为空");
        }
        observation.setHabitat(request.getHabitat().trim());
        observation.setQuantity(quantity(request.getQuantity()));
        observation.setDescription(trimToNull(request.getDescription()));
        BigDecimal longitude = decimal(request.getLongitude(), "longitude");
        BigDecimal latitude = decimal(request.getLatitude(), "latitude");
        validateCoordinates(longitude, latitude);
        observation.setLongitude(longitude);
        observation.setLatitude(latitude);
        observation.setLocationSource(locationSource(request.getLocationSource()));
        observation.setPublicRegion(trimToNull(request.getPublicRegion()));
        observation.setWorkAreaId(IdParser.optional(request.getWorkAreaId(), "workAreaId"));
        observation.setExecutionId(IdParser.optional(request.getExecutionId(), "executionId"));
        observation.setSiteId(IdParser.optional(request.getSiteId(), "siteId"));
        observation.setFlightId(IdParser.optional(request.getFlightId(), "flightId"));
        observation.setIdentifyTaskId(IdParser.optional(request.getIdentifyTaskId(), "identifyTaskId"));
        observation.setVisibility(visibility(request.getVisibility()));
    }

    private List<Long> validateSampleIds(List<String> rawIds, CurrentUser user) {
        if (rawIds == null || rawIds.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        for (String rawId : rawIds) {
            ids.add(IdParser.require(rawId, "sampleId"));
        }
        for (Long sampleId : ids) {
            SpeciesSample sample = sampleMapper.findById(sampleId);
            if (sample == null || sample.getDeletedAt() != null) {
                throw new ApiException(HttpStatus.NOT_FOUND, "SAMPLE_NOT_FOUND", "样本不存在：" + sampleId);
            }
            boolean owner = user.isOwner(sample.getCreatedBy());
            boolean publicApproved = "PUBLIC".equals(sample.getVisibility())
                    && "APPROVED".equals(sample.getReviewStatus());
            boolean sameOrganization = "ORG".equals(sample.getVisibility())
                    && user.organizationId() != null
                    && user.organizationId().equals(sample.getOrganizationId());
            if (!owner && !publicApproved && !sameOrganization) {
                throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权关联样本：" + sampleId);
            }
        }
        return List.copyOf(ids);
    }

    private void replaceSamples(long observationId, List<Long> sampleIds) {
        observationSampleMapper.deleteByObservationId(observationId);
        sampleIds.forEach(sampleId -> observationSampleMapper.insert(observationId, sampleId));
    }

    private Observation requireVisible(long observationId, CurrentUser user) {
        Observation observation = observationMapper.findById(observationId);
        if (observation == null || observation.getDeletedAt() != null) {
            throw notFound();
        }
        boolean owner = user.isOwner(observation.getRecorderId());
        boolean publicApproved = "PUBLIC".equals(observation.getVisibility())
                && "APPROVED".equals(observation.getStatus());
        boolean sameOrganization = "ORG".equals(observation.getVisibility())
                && user.organizationId() != null
                && user.organizationId().equals(observation.getOrganizationId());
        if (!owner && !publicApproved && !sameOrganization) {
            throw forbidden();
        }
        return observation;
    }

    private Observation requireOwned(long observationId, CurrentUser user) {
        Observation observation = observationMapper.findById(observationId);
        if (observation == null || observation.getDeletedAt() != null) {
            throw notFound();
        }
        if (!user.isOwner(observation.getRecorderId())) {
            throw forbidden();
        }
        return observation;
    }

    private void requireEditable(Observation observation) {
        if (!Set.of("DRAFT", "RETURNED").contains(observation.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "OBSERVATION_LOCKED", "当前状态不能编辑或提交");
        }
    }

    private void validateCoordinates(BigDecimal longitude, BigDecimal latitude) {
        if ((longitude == null) != (latitude == null)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COORDINATES", "经纬度必须同时填写或同时为空");
        }
        if (longitude != null
                && (longitude.compareTo(BigDecimal.valueOf(-180)) < 0
                || longitude.compareTo(BigDecimal.valueOf(180)) > 0
                || latitude.compareTo(BigDecimal.valueOf(-90)) < 0
                || latitude.compareTo(BigDecimal.valueOf(90)) > 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COORDINATES", "经纬度超出 WGS84 范围");
        }
    }

    private BigDecimal decimal(String value, String field) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_NUMBER", field + " 格式不正确");
        }
    }

    private BigDecimal quantity(String value) {
        BigDecimal quantity = decimal(value, "quantity");
        if (quantity != null && quantity.signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QUANTITY", "数量不能为负数");
        }
        return quantity;
    }

    private LocalDateTime requireDateTime(String value, String field) {
        if (!hasText(value)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_TIME", field + " 不能为空");
        }
        return parseDateTime(value, field);
    }

    private LocalDateTime parseDateTime(String value, String field) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value.trim()).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(value.trim());
            } catch (DateTimeParseException exception) {
                try {
                    return LocalDate.parse(value.trim()).atStartOfDay();
                } catch (DateTimeParseException finalException) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_TIME", field + " 格式不正确");
                }
            }
        }
    }

    private String status(String value) {
        if (!hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!STATUSES.contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "观察状态不合法");
        }
        return normalized;
    }

    private String visibility(String value) {
        String normalized = hasText(value) ? value.trim().toUpperCase() : "PRIVATE";
        if (!VISIBILITIES.contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_VISIBILITY", "观察可见范围不合法");
        }
        return normalized;
    }

    private String locationSource(String value) {
        if (!hasText(value)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "LOCATION_SOURCE_REQUIRED", "位置来源不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!LOCATION_SOURCES.contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_LOCATION_SOURCE", "位置来源不合法");
        }
        return normalized;
    }

    private int positiveInt(String raw, int defaultValue, int max) {
        if (!hasText(raw)) {
            return defaultValue;
        }
        try {
            return Math.max(1, Math.min(max, Integer.parseInt(raw)));
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE", "分页参数不合法");
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trimToNull(String value) {
        return hasText(value) ? value.trim() : null;
    }

    /** 单条查询物种中文名；未鉴定或物种已删除时返回 null，前端显示“待鉴定”。 */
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

    private ObservationVO toVO(Observation observation, List<Long> sampleIds, String speciesName) {
        return new ObservationVO(
                Long.toString(observation.getId()),
                observation.getSpeciesId() == null ? null : Long.toString(observation.getSpeciesId()),
                speciesName,
                observation.getProvisionalName(),
                observation.getObservedAt(),
                observation.getHabitat(),
                observation.getQuantity(),
                observation.getDescription(),
                observation.getLongitude(),
                observation.getLatitude(),
                observation.getLocationSource(),
                observation.getPublicRegion(),
                idString(observation.getWorkAreaId()),
                idString(observation.getExecutionId()),
                idString(observation.getSiteId()),
                idString(observation.getFlightId()),
                idString(observation.getIdentifyTaskId()),
                observation.getVisibility(),
                observation.getStatus(),
                sampleIds.stream().map(String::valueOf).toList(),
                observation.getCreatedAt());
    }

    private String idString(Long value) {
        return value == null ? null : Long.toString(value);
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "OBSERVATION_NOT_FOUND", "观察记录不存在");
    }

    private ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权访问该观察记录");
    }

    private ApiException stateConflict() {
        return new ApiException(HttpStatus.CONFLICT, "OBSERVATION_STATE_CONFLICT", "观察状态已变化，请刷新后重试");
    }
}
