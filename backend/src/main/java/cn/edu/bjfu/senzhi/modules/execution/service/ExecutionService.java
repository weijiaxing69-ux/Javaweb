package cn.edu.bjfu.senzhi.modules.execution.service;

import cn.edu.bjfu.senzhi.modules.execution.mapper.ExecutionMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("local")
public class ExecutionService {
    // 只操作这九张表，表名和字段名不接收前端随便传的 SQL 内容。
    private static final Map<String, Set<String>> TABLE_FIELDS = Map.ofEntries(
            Map.entry("task_plan", Set.of("task_id", "status", "lock_version", "version_no",
                    "area_snapshot", "requirements", "task_snapshot", "published_by", "published_at")),
            Map.entry("plan_site", Set.of("plan_id", "code", "name", "site_type", "order_no", "geometry",
                    "must_visit", "arrival_radius_m", "max_accuracy_m", "min_photos", "min_audio", "instructions")),
            Map.entry("field_execution", Set.of("task_id", "plan_id", "started_by", "started_at", "ended_at", "summary")),
            Map.entry("position_record", Set.of("execution_id", "user_id", "raw_longitude", "raw_latitude",
                    "measured_at", "accuracy_m", "source", "coordinate_system", "original_payload",
                    "corrected_longitude", "corrected_latitude", "correction_reason")),
            Map.entry("arrival_check", Set.of("execution_id", "site_id", "position_id", "distance_m",
                    "inside_scope", "accuracy_ok", "result", "reason")),
            Map.entry("field_exception", Set.of("execution_id", "site_id", "position_id", "applicant_id",
                    "exception_type", "reason", "waive_arrival", "waive_material", "status",
                    "reviewer_id", "review_note", "reviewed_at")),
            Map.entry("task_submission", Set.of("execution_id", "submitted_by", "submission_no", "summary",
                    "result_snapshot", "status")),
            Map.entry("task_acceptance", Set.of("submission_id", "reviewer_id", "decision", "opinion", "check_snapshot")),
            Map.entry("flight_record", Set.of("execution_id", "operator_id", "flight_no", "started_at",
                    "ended_at", "description", "exception_note")));

    private static final Set<String> JSON_FIELDS = Set.of(
            "area_snapshot", "requirements", "task_snapshot", "geometry", "original_payload",
            "result_snapshot", "check_snapshot");

    private final ExecutionMapper mapper;
    private final ObjectMapper objectMapper;
    private final HttpServletRequest request;
    private final Path uploadDirectory;

    public ExecutionService(ExecutionMapper mapper, ObjectMapper objectMapper, HttpServletRequest request,
                            @Value("${senzhi.storage.local-directory:./runtime/uploads}") String uploadDirectory) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
        this.request = request;
        this.uploadDirectory = Paths.get(uploadDirectory).toAbsolutePath().normalize();
    }

    public List<Map<String, Object>> list(String table) {
        requireLogin();
        return mapper.selectAll(tableName(table));
    }

    public Map<String, Object> get(String table, long id) {
        requireLogin();
        return mapper.selectById(tableName(table), id);
    }

    @Transactional
    public Map<String, Object> create(String table, Map<String, Object> request) {
        requireLogin();
        String tableName = tableName(table);
        Map<String, Object> data = allowedFields(tableName, request);
        mapper.insert(tableName, mapperFields(data), data);
        return mapper.selectById(tableName, ((Number) data.get("id")).longValue());
    }

    @Transactional
    public Map<String, Object> update(String table, long id, Map<String, Object> request) {
        requireLogin();
        String tableName = tableName(table);
        Map<String, Object> data = allowedFields(tableName, request);
        mapper.update(tableName, id, mapperFields(data), data);
        return mapper.selectById(tableName, id);
    }

    @Transactional
    public int delete(String table, long id) {
        requireLogin();
        return mapper.delete(tableName(table), id);
    }

    public List<Map<String, Object>> listObservations(long taskId, long executionId) {
        requireLogin();
        Map<String, Object> execution = requireExecution(taskId, executionId);
        List<Map<String, Object>> observations = mapper.selectObservationsForExecution(executionId);
        for (Map<String, Object> observation : observations) {
            List<Map<String, Object>> media = mapper.selectObservationMedia(number(observation.get("id")));
            observation.put("media", withContentUrls(media));
        }
        return observations;
    }

    @Transactional
    public Map<String, Object> saveObservation(long taskId, long executionId, long siteId,
                                               Long observationId, Map<String, Object> payload) {
        long userId = requireLogin();
        Map<String, Object> execution = requireExecution(taskId, executionId);
        Map<String, Object> site = mapper.selectSiteForPlan(number(execution.get("planId")), siteId);
        if (site == null || !"POINT".equals(site.get("siteType"))) {
            throw badRequest("观察记录需要关联当前执行计划中的走查点。");
        }
        String habitat = text(payload.get("habitat"));
        if (habitat.isBlank()) throw badRequest("请填写观察生境。");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("recorder_id", userId);
        data.put("organization_id", execution.get("organizationId"));
        data.put("work_area_id", execution.get("workAreaId"));
        data.put("execution_id", executionId);
        data.put("site_id", siteId);
        data.put("provisional_name", text(payload.get("provisional_name")).isBlank()
                ? "待鉴定" : text(payload.get("provisional_name")).trim());
        data.put("observed_at", sqlDate(payload.get("observed_at")));
        data.put("habitat", habitat.trim());
        data.put("quantity", payload.get("quantity"));
        data.put("description", payload.get("description"));

        Map<String, Object> position = mapper.selectLatestPositionForSite(executionId, siteId);
        if (position == null) {
            data.put("longitude", null);
            data.put("latitude", null);
            data.put("location_source", "MANUAL");
        } else {
            data.put("longitude", position.get("longitude"));
            data.put("latitude", position.get("latitude"));
            data.put("location_source", position.get("source"));
        }

        if (observationId == null) {
            mapper.insertObservation(data);
            observationId = number(data.get("id"));
        } else {
            Map<String, Object> old = mapper.selectObservationForUpdate(observationId, userId);
            if (old == null || number(old.get("executionId")) != executionId
                    || number(old.get("siteId")) != siteId || !"DRAFT".equals(old.get("status"))) {
                throw badRequest("找不到可编辑的本次观察草稿。");
            }
            data.put("id", observationId);
            mapper.updateObservation(data);
        }
        Map<String, Object> result = mapper.selectObservationById(observationId);
        result.put("media", withContentUrls(mapper.selectObservationMedia(observationId)));
        return result;
    }

    @Transactional
    public List<Map<String, Object>> uploadObservationMedia(long taskId, long observationId, MultipartFile[] files) {
        long userId = requireLogin();
        Map<String, Object> observation = mapper.selectObservationForUpdate(observationId, userId);
        Map<String, Object> context = mapper.selectObservationContext(observationId);
        if (observation == null || context == null || number(context.get("taskId")) != taskId) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到这条观察记录。");
        }
        Map<String, Object> area = new LinkedHashMap<>();
        area.put("organizationId", context.get("organizationId"));
        area.put("workAreaId", context.get("workAreaId"));
        List<Path> savedFiles = new ArrayList<>();
        try {
            List<Map<String, Object>> uploaded = new ArrayList<>();
            for (MultipartFile file : requireFiles(files)) {
                uploaded.add(storeMedia(file, userId, area, observationId, null, savedFiles));
            }
            return uploaded;
        } catch (RuntimeException exception) {
            removeFiles(savedFiles);
            throw exception;
        }
    }

    @Transactional
    public List<Map<String, Object>> uploadFlightMedia(long taskId, long flightId, MultipartFile[] files) {
        long userId = requireLogin();
        Map<String, Object> flight = mapper.selectFlightForTask(taskId, flightId);
        if (flight == null || number(flight.get("operatorId")) != userId) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到当前账号负责的架次。");
        }
        List<Path> savedFiles = new ArrayList<>();
        try {
            List<Map<String, Object>> uploaded = new ArrayList<>();
            for (MultipartFile file : requireFiles(files)) {
                uploaded.add(storeMedia(file, userId, flight, null, flightId, savedFiles));
            }
            return uploaded;
        } catch (RuntimeException exception) {
            removeFiles(savedFiles);
            throw exception;
        }
    }

    public List<Map<String, Object>> listFlightMedia(long taskId, long flightId) {
        requireLogin();
        if (mapper.selectFlightForTask(taskId, flightId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到这条架次记录。");
        }
        return withContentUrls(mapper.selectFlightMedia(taskId, flightId));
    }

    public Map<String, Object> fileContent(long fileId) {
        requireLogin();
        Map<String, Object> file = mapper.selectFileRecord(fileId);
        if (file == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文件不存在。");
        Path path = uploadDirectory.resolve(String.valueOf(file.get("storageKey"))).normalize();
        if (!path.startsWith(uploadDirectory) || !Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文件内容不存在。");
        }
        file.put("path", path);
        return file;
    }

    private Map<String, Object> requireExecution(long taskId, long executionId) {
        Map<String, Object> execution = mapper.selectExecutionForTask(taskId, executionId);
        if (execution == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到该任务的执行批次。");
        return execution;
    }

    private List<MultipartFile> requireFiles(MultipartFile[] files) {
        if (files == null || files.length == 0) throw badRequest("请选择要上传的照片或音频。");
        List<MultipartFile> result = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            if (file.getSize() > 20L * 1024 * 1024) throw badRequest("单个文件不能超过 20 MB。");
            mediaType(file);
            result.add(file);
        }
        if (result.isEmpty()) throw badRequest("所选文件为空。");
        return result;
    }

    private Map<String, Object> storeMedia(MultipartFile file, long userId, Map<String, Object> area,
                                           Long observationId, Long flightId, List<Path> savedFiles) {
        String mediaType = mediaType(file);
        String mimeType = mimeType(file, mediaType);
        String originalName = originalName(file.getOriginalFilename());
        String extension = extension(originalName);
        String storageKey = UUID.randomUUID() + extension;
        Path path = uploadDirectory.resolve(storageKey).normalize();
        try {
            byte[] bytes = file.getBytes();
            String sha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            Map<String, Object> oldSample = mapper.selectSampleBySha256(sha256);
            if (oldSample != null) {
                if (!String.valueOf(oldSample.get("organizationId")).equals(String.valueOf(area.get("organizationId")))
                        || !String.valueOf(oldSample.get("workAreaId")).equals(String.valueOf(area.get("workAreaId")))) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "相同文件已关联到其他作业区，请选择本区文件。");
                }
                long sampleId = number(oldSample.get("sampleId"));
                long fileId = number(oldSample.get("fileId"));
                if (observationId != null) mapper.insertObservationSample(observationId, sampleId);
                if (flightId != null) mapper.insertFileRelation(fileId, "FLIGHT_RECORD", flightId, "ORIGINAL");
                Map<String, Object> reused = new LinkedHashMap<>();
                reused.put("sampleId", sampleId);
                reused.put("fileId", fileId);
                reused.put("originalName", oldSample.get("originalName"));
                reused.put("mimeType", oldSample.get("mimeType"));
                reused.put("mediaType", oldSample.get("mediaType"));
                reused.put("sizeBytes", oldSample.get("sizeBytes"));
                reused.put("sha256", sha256);
                reused.put("contentUrl", "/api/execution/media/" + fileId + "/content");
                return reused;
            }
            Files.createDirectories(uploadDirectory);
            Files.write(path, bytes);
            savedFiles.add(path);

            Map<String, Object> fileData = new LinkedHashMap<>();
            fileData.put("uploaded_by", userId);
            fileData.put("original_name", originalName);
            fileData.put("storage_key", storageKey);
            fileData.put("mime_type", mimeType);
            fileData.put("size_bytes", bytes.length);
            fileData.put("sha256", sha256);
            mapper.insertFileRecord(fileData);
            long fileId = number(fileData.get("id"));

            Map<String, Object> sampleData = new LinkedHashMap<>();
            sampleData.put("file_id", fileId);
            sampleData.put("content_sha256", sha256);
            sampleData.put("media_type", mediaType);
            sampleData.put("source_observation_id", observationId);
            sampleData.put("organization_id", area.get("organizationId"));
            sampleData.put("work_area_id", area.get("workAreaId"));
            sampleData.put("created_by", userId);
            sampleData.put("collected_at", java.time.LocalDateTime.now());
            mapper.insertSpeciesSample(sampleData);
            long sampleId = number(sampleData.get("id"));
            if (observationId != null) mapper.insertObservationSample(observationId, sampleId);
            if (flightId != null) mapper.insertFileRelation(fileId, "FLIGHT_RECORD", flightId, "ORIGINAL");

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("sampleId", sampleId);
            result.put("fileId", fileId);
            result.put("originalName", originalName);
            result.put("mimeType", mimeType);
            result.put("mediaType", mediaType);
            result.put("sizeBytes", bytes.length);
            result.put("sha256", sha256);
            result.put("contentUrl", "/api/execution/media/" + fileId + "/content");
            return result;
        } catch (IOException | NoSuchAlgorithmException exception) {
            try { Files.deleteIfExists(path); } catch (IOException ignored) { }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "文件保存失败，请重试。");
        }
    }

    private String mediaType(MultipartFile file) {
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String name = String.valueOf(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        if (contentType.startsWith("image/") || name.matches(".*\\.(jpg|jpeg|png|gif|webp)$")) return "IMAGE";
        if (contentType.startsWith("audio/") || name.matches(".*\\.(mp3|wav|ogg|m4a|aac|flac|webm)$")) return "AUDIO";
        throw badRequest("只支持图片或音频文件。");
    }

    private String mimeType(MultipartFile file, String mediaType) {
        String contentType = file.getContentType();
        if (contentType != null && (contentType.startsWith("image/") || contentType.startsWith("audio/"))) return contentType;
        if (mediaType.equals("IMAGE")) return "image/jpeg";
        return "audio/mpeg";
    }

    private String extension(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0) return "";
        String extension = name.substring(dot).toLowerCase(Locale.ROOT);
        if (extension.matches("\\.(jpg|jpeg|png|gif|webp|mp3|wav|ogg|m4a|aac|flac|webm)")) return extension;
        return "";
    }

    private String originalName(String name) {
        if (name == null || name.isBlank()) return "media";
        String clean = name.replace('\\', '/');
        clean = clean.substring(clean.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "");
        if (clean.length() > 255) clean = clean.substring(clean.length() - 255);
        return clean.isBlank() ? "media" : clean;
    }

    private List<Map<String, Object>> withContentUrls(List<Map<String, Object>> files) {
        for (Map<String, Object> file : files) {
            Object id = file.get("fileId");
            if (id != null) file.put("contentUrl", "/api/execution/media/" + id + "/content");
        }
        return files;
    }

    private void removeFiles(List<Path> files) {
        for (Path path : files) {
            try { Files.deleteIfExists(path); } catch (IOException ignored) { }
        }
    }

    private String sqlDate(Object value) {
        if (value == null || String.valueOf(value).isBlank()) return java.time.LocalDateTime.now().toString().replace('T', ' ');
        String date = String.valueOf(value).trim().replace('T', ' ');
        if (date.length() == 10) return date + " 12:00:00";
        if (date.length() == 16) return date + ":00";
        return date;
    }

    private String text(Object value) { return value == null ? "" : String.valueOf(value); }

    private long number(Object value) {
        if (value instanceof Number number) return number.longValue();
        if (value == null) return 0;
        return Long.parseLong(String.valueOf(value));
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private long requireLogin() {
        HttpSession session = request.getSession(false);
        Object currentUserId = session == null ? null : session.getAttribute("currentUserId");
        if (currentUserId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先选择工作身份。");
        }
        return number(currentUserId);
    }

    private String tableName(String table) {
        if (!TABLE_FIELDS.containsKey(table)) throw new IllegalArgumentException("不支持的数据表：" + table);
        return table;
    }

    private Map<String, Object> allowedFields(String table, Map<String, Object> request) {
        Map<String, Object> data = new LinkedHashMap<>();
        Set<String> allowed = TABLE_FIELDS.get(table);
        for (String name : allowed) {
            if (request.containsKey(name)) {
                Object value = request.get(name);
                if (JSON_FIELDS.contains(name) && value != null && !(value instanceof String)) value = toJson(value);
                data.put(name, value);
            }
        }
        if (data.isEmpty()) throw new IllegalArgumentException("请求里没有可写入的字段。");
        return data;
    }

    private List<Map<String, Object>> mapperFields(Map<String, Object> data) {
        List<Map<String, Object>> fields = new ArrayList<>();
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            Map<String, Object> field = new LinkedHashMap<>();
            field.put("name", entry.getKey());
            field.put("value", entry.getValue());
            fields.add(field);
        }
        return fields;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("JSON字段格式不正确。");
        }
    }
}
