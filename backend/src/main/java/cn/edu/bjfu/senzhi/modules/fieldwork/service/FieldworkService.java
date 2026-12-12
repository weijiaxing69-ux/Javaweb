package cn.edu.bjfu.senzhi.modules.fieldwork.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.stream.Collectors;

import cn.edu.bjfu.senzhi.modules.fieldwork.dto.AddMemberRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.BulkMemberStatusRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.CreateOrganizationRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.MemberStatusRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.SaveProjectRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.SaveWorkAreaRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.mapper.FieldworkMapper;
import cn.edu.bjfu.senzhi.integration.map.CoordinateTransform;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("local & member6-demo")
public class FieldworkService {
    private static final ZoneId DATABASE_ZONE = ZoneId.of("Asia/Shanghai");
    private final FieldworkMapper mapper;
    private final HttpServletRequest request;
    private final ObjectMapper objectMapper;
    private final PlanSpatialValidator spatialValidator;
    private final GeoJsonGeometryParser geometryParser;

    public FieldworkService(FieldworkMapper mapper, HttpServletRequest request, ObjectMapper objectMapper,
                            PlanSpatialValidator spatialValidator, GeoJsonGeometryParser geometryParser) {
        this.mapper = mapper;
        this.request = request;
        this.objectMapper = objectMapper;
        this.spatialValidator = spatialValidator;
        this.geometryParser = geometryParser;
    }

    public Map<String, Object> context() {
        Actor actor = actor();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userId", actor.userId());
        result.put("displayName", actor.displayName());
        result.put("roleCode", actor.roleCode());
        if (actor.systemAdmin()) {
            result.put("organizationId", null);
            result.put("organizationName", "平台管理");
        } else {
            Map<String, Object> organization = mapper.selectManagerOrganization(actor.userId());
            if (organization == null) throw forbidden("当前账号未被授权为有效单位管理员。");
            Map<String, Object> overview = mapper.selectOrganizationOverview(number(organization.get("organizationId")));
            if (overview == null) throw forbidden("当前账号所属单位已停用。");
            result.putAll(overview);
        }
        return result;
    }

    public List<Map<String, Object>> demoManagerIdentities() {
        List<Map<String, Object>> choices = new ArrayList<>();
        for (String username : List.of("member6-demo", "member6-sample-manager-b", "member6-sample-manager-c")) {
            Map<String, Object> user = mapper.selectActor(username);
            if (user == null || !Set.of(String.valueOf(user.get("roleCodes")).split(",")).contains("ORG_MANAGER")) continue;
            Map<String, Object> organization = mapper.selectManagerOrganization(number(user.get("userId")));
            if (organization == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("identity", username);
            item.put("displayName", user.get("displayName"));
            item.put("organizationName", organization.get("organizationName"));
            choices.add(item);
        }
        return choices;
    }

    public List<Map<String, Object>> organizations() {
        actorAdmin();
        return mapper.selectOrganizations();
    }

    public List<Map<String, Object>> managerCandidates() {
        actorAdmin();
        return mapper.selectManagerCandidates().stream()
                .filter(user -> mapper.countActiveMembership(number(user.get("userId"))) == 0)
                .toList();
    }

    @Transactional
    public Map<String, Object> createOrganization(CreateOrganizationRequest input) {
        Actor actor = actorAdmin();
        String name = requiredText(input.name(), "请输入单位名称。", 160);
        long managerId = input.managerUserId();
        requireManagerRole(managerId);
        if (mapper.countActiveMembership(managerId) > 0) {
            throw conflict("该负责人已属于其他单位，请选择尚未授权的单位管理员。");
        }
        mapper.insertOrganization(name, clean(input.description()), actor.userId());
        long organizationId = mapper.selectLastInsertId();
        mapper.insertOrganizationManager(organizationId, managerId);
        return Map.of("organizationId", organizationId);
    }

    @Transactional
    public void authorizeManager(long organizationId, long managerId) {
        actorAdmin();
        requireOrganization(organizationId);
        requireManagerRole(managerId);
        if (mapper.countActiveMembership(managerId) > 0
                && mapper.countMemberInOrganization(organizationId, managerId) == 0) {
            throw conflict("该负责人已属于其他单位，不能跨单位重复授权。");
        }
        mapper.insertOrganizationManager(organizationId, managerId);
    }

    public List<Map<String, Object>> members() {
        Actor actor = actorManager();
        return mapper.selectMembers(actor.organizationId());
    }

    public List<Map<String, Object>> memberCandidates() {
        Actor actor = actorManager();
        return mapper.selectMemberCandidates(actor.organizationId());
    }

    @Transactional
    public void addMember(AddMemberRequest input) {
        Actor actor = actorManager();
        long userId = input.userId();
        if (mapper.countWorkerCandidate(userId) != 1) throw badRequest("请选择已注册的外业执行人员。");
        if (mapper.countActiveMembership(userId) > 0) throw conflict("该人员已加入其他单位。");
        mapper.insertOrganizationMember(actor.organizationId(), userId, "WORKER");
    }

    @Transactional
    public void updateMemberStatus(long userId, MemberStatusRequest input) {
        Actor actor = actorManager();
        String status = normalizedStatus(input.status());
        if (mapper.updateMemberStatus(actor.organizationId(), userId, status) != 1) {
            throw notFound("未找到本单位的可维护外业成员。");
        }
    }

    @Transactional
    public void updateMemberStatuses(BulkMemberStatusRequest input) {
        Actor actor = actorManager();
        String status = normalizedStatus(input.status());
        List<Long> ids = unique(input.userIds());
        List<Long> eligible = mapper.selectOrganizationMemberIds(actor.organizationId(), ids);
        if (eligible.size() != ids.size()) throw badRequest("所选成员中包含其他单位或无权维护的账号，请刷新列表。");
        for (Long userId : ids) mapper.updateMemberStatus(actor.organizationId(), userId, status);
    }

    public List<Map<String, Object>> projects() {
        Actor actor = actorManager();
        return mapper.selectProjects(actor.organizationId());
    }

    public Map<String, Object> project(long projectId) {
        return projects().stream().filter(item -> number(item.get("projectId")) == projectId)
                .findFirst().orElseThrow(() -> notFound("没有找到本单位内的调查项目。"));
    }

    public Map<String, Object> workAreas(int page, int pageSize, String query) {
        Actor actor = actorManager();
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(100, pageSize));
        String search = clean(query);
        int total = mapper.countWorkAreas(actor.organizationId(), search);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", mapper.selectWorkAreasPage(actor.organizationId(), search, (safePage - 1) * safeSize, safeSize));
        result.put("total", total);
        result.put("page", safePage);
        result.put("pageSize", safeSize);
        return result;
    }

    public Map<String, Object> workArea(long workAreaId) {
        Actor actor = actorManager();
        Map<String, Object> result = mapper.selectWorkArea(workAreaId, actor.organizationId());
        if (result == null) throw notFound("没有找到本单位的作业区。");
        return result;
    }

    public List<Map<String, Object>> workAreaVersions(long workAreaId) {
        Actor actor = actorManager();
        requireWorkArea(workAreaId, actor.organizationId());
        return mapper.selectWorkAreaVersions(workAreaId, actor.organizationId());
    }

    public Map<String, Object> workAreaOptions() {
        Actor actor = actorManager();
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("managers", mapper.selectMembers(actor.organizationId()).stream()
                .filter(member -> "MANAGER".equals(member.get("duty")) && "ACTIVE".equals(member.get("status"))).toList());
        return options;
    }

    @Transactional
    public Map<String, Object> saveWorkArea(SaveWorkAreaRequest input) {
        Actor actor = actorManager();
        String name = requiredText(input.name(), "请输入作业区名称。", 160);
        String habitat = requiredText(input.habitat(), "请填写作业区生境。", 4000);
        String adminRegion = requiredText(input.adminRegion(), "请填写行政区划。", 160);
        String shapeType = input.shapeType() == null ? "POLYGON" : input.shapeType();
        String source = input.source() == null ? "MANUAL" : input.source();
        String coordinateSystem = input.coordinateSystem() == null ? "WGS84" : input.coordinateSystem();
        if (("GPS".equals(source) || "SYSTEM".equals(source))
                && (input.measuredAt() == null || input.accuracyM() == null)) {
            throw badRequest("设备定位必须同时保存定位时间和精度米数。");
        }
        String sourceReason = clean(input.sourceReason());
        if (("MAP".equals(source) || "MANUAL".equals(source) || "TEST".equals(source))
                && (sourceReason == null || sourceReason.isBlank())) {
            throw badRequest("地图选点、手工输入或测试模拟中心点必须填写来源说明。");
        }
        if (input.measuredAt() != null && input.measuredAt().isAfter(OffsetDateTime.now().plusMinutes(5))) {
            throw badRequest("定位时间不能晚于当前时间超过5分钟。");
        }
        java.time.LocalDateTime measuredAt = input.measuredAt() == null ? null
                : input.measuredAt().atZoneSameInstant(DATABASE_ZONE).toLocalDateTime().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        JsonNode normalizedBoundary;
        java.math.BigDecimal centerLongitude;
        java.math.BigDecimal centerLatitude;
        try {
            normalizedBoundary = CoordinateTransform.geometryToWgs84(input.boundary(), coordinateSystem, objectMapper);
            double[] center = CoordinateTransform.toWgs84(input.centerLongitude().doubleValue(),
                    input.centerLatitude().doubleValue(), coordinateSystem);
            centerLongitude = java.math.BigDecimal.valueOf(center[0]).setScale(7, java.math.RoundingMode.HALF_UP);
            centerLatitude = java.math.BigDecimal.valueOf(center[1]).setScale(7, java.math.RoundingMode.HALF_UP);
        } catch (RuntimeException exception) {
            throw badRequest("无法识别坐标系或坐标内容，请使用WGS84、GCJ-02或BD-09坐标。");
        }
        if ("CIRCLE".equals(shapeType) && input.radiusM() == null) throw badRequest("圆形边界必须填写半径（米）。");
        if (!"CIRCLE".equals(shapeType) && input.radiusM() != null) throw badRequest("只有圆形边界需要填写半径。");
        validateWorkAreaBoundary(normalizedBoundary, centerLongitude, centerLatitude);
        long managerId = input.managerUserId() == null ? actor.userId() : input.managerUserId();
        if (mapper.countManagerInOrganization(actor.organizationId(), managerId) != 1) {
            throw badRequest("作业区负责人必须是本单位有效管理员。");
        }
        String boundaryJson = writeGeometry(normalizedBoundary);
        long workAreaId;
        int version;
        boolean newVersion;
        Map<String, Object> old = null;
        if (input.workAreaId() == null) {
            mapper.insertWorkArea(actor.organizationId(), managerId, name, habitat, clean(input.keySpecies()), adminRegion,
                    centerLongitude, centerLatitude, measuredAt, input.accuracyM(), sourceReason, source, shapeType, input.radiusM(), boundaryJson);
            workAreaId = mapper.selectLastInsertId();
            version = 1;
            newVersion = true;
        } else {
            workAreaId = input.workAreaId();
            old = requireWorkArea(workAreaId, actor.organizationId());
            JsonNode oldBoundary = readGeometry(String.valueOf(old.get("boundaryJson")));
            newVersion = !oldBoundary.equals(normalizedBoundary)
                    || decimal(old.get("centerLongitude")).compareTo(centerLongitude) != 0
                    || decimal(old.get("centerLatitude")).compareTo(centerLatitude) != 0
                    || !shapeType.equals(old.get("shapeType"))
                    || !sameDecimal(old.get("radiusM"), input.radiusM())
                    || !source.equals(old.get("centerSource"))
                    || !java.util.Objects.equals(sourceReason, old.get("sourceReason"))
                    || !sameDecimal(old.get("accuracyM"), input.accuracyM())
                    || !sameMeasuredAt(old.get("measuredAt"), measuredAt);
            version = Math.toIntExact(number(old.get("boundaryVersion"))) + (newVersion ? 1 : 0);
            mapper.updateWorkArea(actor.organizationId(), workAreaId, managerId, name, habitat,
                    clean(input.keySpecies()), adminRegion, centerLongitude, centerLatitude, measuredAt, input.accuracyM(),
                    sourceReason, source, shapeType, input.radiusM(), version, boundaryJson);
        }
        if (newVersion) {
            mapper.insertWorkAreaBoundaryVersion(workAreaId, version, centerLongitude, centerLatitude, measuredAt,
                    input.accuracyM(), sourceReason, source, shapeType, input.radiusM(), boundaryJson, actor.userId());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("workAreaId", workAreaId);
        result.put("boundaryVersion", version);
        result.put("boundaryChanged", newVersion);
        return result;
    }

    @Transactional
    public void updateWorkAreaStatus(long workAreaId, String rawStatus) {
        Actor actor = actorManager();
        String status = normalizedWorkAreaStatus(rawStatus);
        requireWorkArea(workAreaId, actor.organizationId());
        if (mapper.updateWorkAreaStatus(actor.organizationId(), workAreaId, status) != 1) {
            throw notFound("没有找到本单位可维护的作业区。");
        }
    }

    @Transactional
    public void updateWorkAreaStatuses(List<Long> workAreaIds, String rawStatus) {
        Actor actor = actorManager();
        String status = normalizedWorkAreaStatus(rawStatus);
        List<Long> ids = unique(workAreaIds);
        List<Long> eligible = mapper.selectOrganizationWorkAreaIdsIncludingDisabled(actor.organizationId(), ids);
        if (eligible.size() != ids.size()) throw badRequest("所选区域中包含其他单位或无权维护的作业区。");
        for (Long id : ids) mapper.updateWorkAreaStatus(actor.organizationId(), id, status);
    }

    @Transactional
    public void deleteWorkAreas(List<Long> workAreaIds) {
        Actor actor = actorManager();
        List<Long> ids = unique(workAreaIds);
        List<Long> eligible = mapper.selectOrganizationWorkAreaIdsIncludingDisabled(actor.organizationId(), ids);
        if (eligible.size() != ids.size()) throw badRequest("所选区域中包含其他单位或无权维护的作业区。");
        for (Long id : ids) {
            if (mapper.countWorkAreaHistory(id) > 0) {
                throw conflict("作业区已有任务、现场记录或分区，不能删除；请将其停用以保留历史证据。");
            }
            if (mapper.countProjectWorkAreaLinks(id) > 0) {
                throw conflict("作业区仍关联调查项目，请先调整项目区域后再删除。");
            }
        }
        for (Long id : ids) mapper.softDeleteWorkArea(actor.organizationId(), id);
    }

    private Map<String, Object> requireWorkArea(long workAreaId, long organizationId) {
        Map<String, Object> area = mapper.selectWorkArea(workAreaId, organizationId);
        if (area == null) throw notFound("没有找到本单位的作业区。");
        return area;
    }

    private void validateWorkAreaBoundary(JsonNode boundary, java.math.BigDecimal longitude, java.math.BigDecimal latitude) {
        if (boundary == null || !boundary.isObject() || !"Polygon".equals(boundary.path("type").asText())) {
            throw badRequest("作业区边界必须是WGS84 Polygon。");
        }
        JsonNode rings = boundary.path("coordinates");
        if (!rings.isArray() || rings.size() != 1) throw badRequest("作业区边界暂不支持内部孔洞。");
        try {
            if (!spatialValidator.isValidBoundary(boundary)) throw badRequest("作业区边界无效、面积为零或存在自相交。");
            JsonNode center = objectMapper.createObjectNode().put("type", "Point")
                    .set("coordinates", objectMapper.createArrayNode().add(longitude).add(latitude));
            if (!geometryParser.parseBoundary(boundary).covers(geometryParser.parsePlanGeometry(center))) {
                throw badRequest("作业区中心点必须位于边界内。");
            }
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw badRequest("边界坐标格式无效，请检查经度、纬度和闭合顶点。");
        }
    }

    private String writeGeometry(JsonNode geometry) {
        try { return objectMapper.writeValueAsString(geometry); }
        catch (JsonProcessingException exception) { throw badRequest("边界无法编码，请重新绘制。"); }
    }

    private JsonNode readGeometry(String json) {
        try { return objectMapper.readTree(json); }
        catch (JsonProcessingException exception) { throw badRequest("现有边界数据不可读取，请联系管理员。"); }
    }

    private static java.math.BigDecimal decimal(Object value) {
        return value instanceof java.math.BigDecimal number ? number : new java.math.BigDecimal(String.valueOf(value));
    }

    private static boolean sameDecimal(Object left, java.math.BigDecimal right) {
        if (left == null || right == null) return left == null && right == null;
        return decimal(left).compareTo(right) == 0;
    }

    private static boolean sameMeasuredAt(Object left, java.time.LocalDateTime right) {
        if (left == null || right == null) return left == null && right == null;
        java.time.LocalDateTime timestamp = left instanceof java.sql.Timestamp value ? value.toLocalDateTime()
                : left instanceof java.time.LocalDateTime value ? value
                : java.time.LocalDateTime.parse(String.valueOf(left).replace(' ', 'T'));
        return timestamp.truncatedTo(java.time.temporal.ChronoUnit.MILLIS).equals(right);
    }

    public Map<String, Object> projectOptions() {
        Actor actor = actorManager();
        List<Map<String, Object>> members = mapper.selectMembers(actor.organizationId());
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("managers", members.stream().filter(member -> "MANAGER".equals(member.get("duty"))
                && "ACTIVE".equals(member.get("status"))).toList());
        options.put("members", members.stream().filter(member -> "WORKER".equals(member.get("duty"))
                && "ACTIVE".equals(member.get("status"))).toList());
        options.put("workAreas", mapper.selectWorkAreas(actor.organizationId()));
        return options;
    }

    public List<Map<String, Object>> projectMembers() {
        Actor actor = actorManager();
        return mapper.selectMembers(actor.organizationId()).stream()
                .filter(member -> "WORKER".equals(member.get("duty")) && "ACTIVE".equals(member.get("status")))
                .toList();
    }

    @Transactional
    public Map<String, Object> saveProject(SaveProjectRequest input) {
        Actor actor = actorManager();
        long organizationId = actor.organizationId();
        String name = requiredText(input.name(), "请输入项目名称。", 180);
        long managerId = input.managerUserId();
        if (mapper.countManagerInOrganization(organizationId, managerId) != 1) {
            throw badRequest("项目负责人必须是本单位已授权的单位管理员。");
        }

        List<Long> memberIds = unique(input.memberUserIds());
        if (!memberIds.isEmpty()) {
            List<Long> validMembers = mapper.selectOrganizationWorkerIds(organizationId, memberIds);
            if (validMembers.size() != memberIds.size()) throw badRequest("项目参与人员必须是本单位有效外业成员。");
        }
        List<Long> areaIds = unique(input.workAreaIds());
        if (areaIds.isEmpty()) throw badRequest("请至少关联一个本单位作业区。");
        List<Long> validAreas = mapper.selectOrganizationWorkAreaIds(organizationId, areaIds);
        if (validAreas.size() != areaIds.size()) throw badRequest("项目作业区必须来自本单位。");

        long projectId;
        if (input.projectId() == null) {
            mapper.insertProject(organizationId, managerId, name, clean(input.description()));
            projectId = mapper.selectLastInsertId();
        } else {
            projectId = input.projectId();
            if (mapper.countProjectInOrganization(projectId, organizationId) != 1) {
                throw notFound("没有找到本单位内可维护的项目。");
            }
            mapper.updateProject(organizationId, projectId, managerId, name, clean(input.description()));
            mapper.disableProjectMembers(projectId);
            mapper.deleteProjectAreas(projectId);
        }
        for (Long memberId : memberIds) mapper.upsertProjectMember(projectId, memberId);
        for (Long areaId : areaIds) mapper.insertProjectArea(projectId, areaId);
        return Map.of("projectId", projectId);
    }

    @Transactional
    public void archiveProject(long projectId) {
        Actor actor = actorManager();
        if (mapper.countProjectInOrganization(projectId, actor.organizationId()) != 1) {
            throw notFound("没有找到本单位内可归档的项目。");
        }
        mapper.archiveProject(actor.organizationId(), projectId);
    }

    @Transactional
    public void updateOrganizationStatus(long organizationId, String status) {
        actorAdmin();
        requireOrganization(organizationId);
        mapper.updateOrganizationStatus(organizationId, normalizedOrganizationStatus(status));
    }

    private Actor actorAdmin() {
        Actor actor = actor();
        if (!actor.systemAdmin()) throw forbidden("仅平台管理员可以管理单位和管理员授权。");
        return actor;
    }

    private Actor actorManager() {
        Actor actor = actor();
        if (actor.systemAdmin() || !actor.roleCode().equals("ORG_MANAGER")) {
            throw forbidden("仅单位管理员可以维护本单位成员和项目。");
        }
        Map<String, Object> org = mapper.selectManagerOrganization(actor.userId());
        if (org == null) throw forbidden("当前账号未被授权为有效单位管理员。");
        return new Actor(actor.userId(), actor.displayName(), actor.roleCode(),
                number(org.get("organizationId")), String.valueOf(org.get("organizationName")), false);
    }

    private Actor actor() {
        jakarta.servlet.http.HttpSession session = request.getSession(false);
        Object currentUserId = session == null ? null : session.getAttribute("currentUserId");
        if (currentUserId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先选择有效的工作身份。");
        long selectedUserId;
        try { selectedUserId = Long.parseLong(String.valueOf(currentUserId)); }
        catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "登录状态无效，请重新选择身份。");
        }
        Map<String, Object> user = mapper.selectActorById(selectedUserId);
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "演示身份不存在或已停用，请先运行成员目录种子脚本。");
        long userId = number(user.get("userId"));
        Set<String> roles = Set.of(String.valueOf(user.get("roleCodes")).split(","));
        if (roles.contains("SYSTEM_ADMIN")) return new Actor(userId, String.valueOf(user.get("displayName")), "SYSTEM_ADMIN", 0, "", true);
        if (roles.contains("ORG_MANAGER")) return new Actor(userId, String.valueOf(user.get("displayName")), "ORG_MANAGER", 0, "", false);
        throw forbidden("当前演示身份没有单位管理权限。");
    }

    private void requireManagerRole(long userId) {
        if (mapper.countManagerRole(userId) != 1) throw badRequest("所选账号没有单位管理员授权。");
    }

    private void requireOrganization(long organizationId) {
        if (mapper.countOrganization(organizationId) != 1) throw notFound("没有找到该单位。");
    }

    private static List<Long> unique(List<Long> values) {
        if (values == null || values.isEmpty()) return List.of();
        return new ArrayList<>(values.stream().filter(value -> value != null && value > 0).collect(Collectors.toCollection(java.util.LinkedHashSet::new)));
    }

    private static long number(Object value) { return value instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(value)); }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String requiredText(String value, String error, int maxLength) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty() || text.length() > maxLength) throw badRequest(error);
        return text;
    }
    private static String normalizedStatus(String status) {
        if ("ACTIVE".equalsIgnoreCase(status)) return "ACTIVE";
        if ("DISABLED".equalsIgnoreCase(status)) return "DISABLED";
        throw badRequest("成员状态只允许启用或停用。");
    }
    private static String normalizedOrganizationStatus(String status) {
        if ("ACTIVE".equalsIgnoreCase(status)) return "ACTIVE";
        if ("DISABLED".equalsIgnoreCase(status)) return "DISABLED";
        throw badRequest("单位状态只允许启用或停用。");
    }
    private static String normalizedWorkAreaStatus(String status) {
        if ("ACTIVE".equalsIgnoreCase(status)) return "ACTIVE";
        if ("DISABLED".equalsIgnoreCase(status)) return "DISABLED";
        throw badRequest("作业区状态只允许启用或停用。");
    }
    private static ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private static ResponseStatusException forbidden(String message) { return new ResponseStatusException(HttpStatus.FORBIDDEN, message); }
    private static ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private static ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
    private record Actor(long userId, String displayName, String roleCode, long organizationId,
                         String organizationName, boolean systemAdmin) { }
}
