package cn.edu.bjfu.senzhi.modules.admin.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.admin.mapper.AdminStatsMapper;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Service;

/** 系统概览：统计口径、筛选条件和导出口径集中在这里，前端只负责展示。 */
@Service
public class AdminOverviewService {

    private static final List<String> TASK_STATES = List.of(
            "DRAFT", "PENDING_ACCEPT", "PENDING_START", "RUNNING",
            "PENDING_REVIEW", "NEEDS_CORRECTION", "COMPLETED", "CANCELLED", "ARCHIVED");

    private final AdminStatsMapper stats;

    public AdminOverviewService(AdminStatsMapper stats) {
        this.stats = stats;
    }

    /** 日期参数是 yyyy-MM-dd，转成当天 00:00 至 23:59:59；非法格式返回 400。 */
    private LocalDateTime start(String date) {
        if (date == null || date.isBlank()) return null;
        try {
            return LocalDate.parse(date).atStartOfDay();
        } catch (RuntimeException ex) {
            throw ApiException.bad("日期格式应为 yyyy-MM-dd");
        }
    }

    private LocalDateTime end(String date) {
        if (date == null || date.isBlank()) return null;
        try {
            return LocalDate.parse(date).atTime(23, 59, 59);
        } catch (RuntimeException ex) {
            throw ApiException.bad("日期格式应为 yyyy-MM-dd");
        }
    }

    private String category(String value) {
        if (value == null || value.isBlank()) return null;
        if (!Set.of("ANIMAL", "PLANT").contains(value)) throw ApiException.bad("类别只能是 ANIMAL 或 PLANT");
        return value;
    }

    public Map<String, Object> options() {
        return Map.of("organizations", stats.organizationOptions());
    }

    public Map<String, Object> overview(
            String category, Long organizationId, Long workAreaId, String from, String to) {
        String cat = category(category);
        LocalDateTime startAt = start(from);
        LocalDateTime endAt = end(to);

        Map<String, Object> counts = new LinkedHashMap<>(
                stats.counts(cat, organizationId, workAreaId, startAt, endAt));
        List<Map<String, Object>> taskStates = stats.taskStates(organizationId, workAreaId, startAt, endAt);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (String status : TASK_STATES) byStatus.put(status, 0L);
        long activeTasks = 0;
        for (Map<String, Object> row : taskStates) {
            String status = String.valueOf(row.get("status"));
            long total = ((Number) row.get("total")).longValue();
            byStatus.put(status, total);
            if (Set.of("PENDING_ACCEPT", "PENDING_START", "RUNNING", "PENDING_REVIEW", "NEEDS_CORRECTION").contains(status)) {
                activeTasks += total;
            }
        }
        counts.put("activeTaskTotal", activeTasks);

        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("category", cat);
        filters.put("organizationId", organizationId);
        filters.put("workAreaId", workAreaId);
        filters.put("from", from);
        filters.put("to", to);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("generatedAt", OffsetDateTime.now(ZoneOffset.ofHours(8)).toString());
        result.put("filters", filters);
        result.put("counts", counts);
        result.put("taskStates", byStatus.entrySet().stream()
                .map(entry -> Map.of("status", entry.getKey(), "total", entry.getValue()))
                .toList());
        result.put("workAreas", stats.workAreas(organizationId));
        result.put("subareas", stats.subareas(organizationId, workAreaId));
        result.put("recentSpecies", stats.recentSpecies(cat, 6));
        result.put("recentTasks", stats.recentTasks(organizationId, workAreaId, 6));
        return result;
    }

    public Map<String, Object> logs(int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        long total = stats.logCount();
        List<Map<String, Object>> items = stats.logs(safeSize, (safePage - 1) * safeSize);
        return Map.of("items", items, "total", total, "page", safePage, "pageSize", safeSize);
    }

    /** 导出任务 / 样本 / 观察为 CSV，坐标列注明坐标系和来源。 */
    public Map<String, String> export(
            String type, Long organizationId, Long workAreaId, String from, String to) {
        LocalDateTime startAt = start(from);
        LocalDateTime endAt = end(to);
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        String fileName;
        String content;
        switch (type == null ? "" : type) {
            case "tasks" -> {
                fileName = "tasks-" + stamp + ".csv";
                content = csv(
                        List.of("任务编号", "任务名称", "所属单位", "项目", "作业区", "执行方式", "状态", "开始时间", "结束时间", "负责人"),
                        List.of("taskNo", "name", "organizationName", "projectName", "workAreaName", "method", "status", "startsAt", "endsAt", "leaderName"),
                        stats.exportTasks(organizationId, workAreaId, startAt, endAt));
            }
            case "samples" -> {
                fileName = "samples-" + stamp + ".csv";
                content = csv(
                        List.of("样本编号", "介质", "物种", "所属单位", "作业区", "审核状态", "采集时间"),
                        List.of("id", "mediaType", "speciesName", "organizationName", "workAreaName", "reviewStatus", "collectedAt"),
                        stats.exportSamples(organizationId, workAreaId, startAt, endAt));
            }
            case "observations" -> {
                fileName = "observations-" + stamp + ".csv";
                content = csv(
                        List.of("观察编号", "物种", "暂定名", "所属单位", "作业区", "数量", "观察时间", "经度(WGS84)", "纬度(WGS84)", "位置来源"),
                        List.of("id", "speciesName", "provisionalName", "organizationName", "workAreaName", "quantity", "observedAt", "longitude", "latitude", "locationSource"),
                        stats.exportObservations(organizationId, workAreaId, startAt, endAt));
            }
            default -> throw ApiException.bad("导出类型只能是 tasks、samples 或 observations");
        }
        return Map.of("fileName", fileName, "content", content);
    }

    /**
     * 生成 CSV：按 keys 顺序取值，避免 Map 无序导致列错位；
     * 逗号、引号和换行都转义，空值输出空串。
     */
    private String csv(List<String> headers, List<String> keys, List<Map<String, Object>> rows) {
        StringBuilder builder = new StringBuilder();
        builder.append(String.join(",", headers)).append('\n');
        for (Map<String, Object> row : rows) {
            List<String> cells = new ArrayList<>();
            for (String key : keys) cells.add(cell(row.get(key)));
            builder.append(String.join(",", cells)).append('\n');
        }
        return builder.toString();
    }

    private String cell(Object value) {
        if (value == null) return "";
        String text = String.valueOf(value).replace('\n', ' ').replace('\r', ' ');
        if (text.contains(",") || text.contains("\"") || text.contains(" ")) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }
}
