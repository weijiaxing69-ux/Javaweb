package cn.edu.bjfu.senzhi.modules.community.mapper;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 社区模块的封闭字段白名单。所有动态 SQL 的表名与列名仅允许在此登记，
 * 防止 SQL 注入；与 fieldwork 模块的 FieldworkSql 保持一致范式。
 */
public class CommunitySql {
    public static final Map<String,Set<String>> COLUMNS = new LinkedHashMap<>();
    static {
        register("post", "author_id category observation_id status published_revision_id published_at simhash deleted_at");
        register("post_revision", "post_id revision_no title body status");
        register("comment", "post_id author_id content status deleted_at");
        register("post_like", "post_id user_id is_active");
        register("report", "reporter_id post_id comment_id reason status handled_by handle_note");
        register("content_review", "target_type target_id reviewer_id decision reason reviewed_snapshot");
        register("expert_application", "user_id application_no direction biography status reviewed_by reviewed_at review_note deleted_at");
        register("expert_profile", "user_id direction biography status last_approved_application_id approved_at deleted_at");
        register("expert_question", "asker_id title background assigned_expert_id status is_public source_identify_id source_observation_id source_message_id deleted_at");
        register("expert_message", "question_id author_id message_type content");
        register("verification", "expert_user_id question_id observation_id identify_task_id conclusion concluded_species_id opinion");
    }
    static void register(String table, String fields) { COLUMNS.put(table, Set.of(fields.split(" "))); }
    static String table(Map<String,Object> p) {
        String table = (String) p.get("table");
        if (!COLUMNS.containsKey(table)) throw new IllegalArgumentException("Unsupported table");
        return "`" + table + "`";
    }
    public String select(Map<String,Object> p) { return "SELECT * FROM " + table(p) + " WHERE " + p.get("where") + " ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}"; }
    public String count(Map<String,Object> p) { return "SELECT COUNT(*) FROM " + table(p) + " WHERE " + p.get("where"); }
    /** 帖子列表聚合查询：一条 SQL 带出 like_count / comment_count / title，消除逐行 N+1。表名与列名均为固定常量，仅 where 由调用方白名单字段拼接。 */
    public String selectPostSummaries(Map<String,Object> p) {
        return "SELECT p.*, "
            + "(SELECT COUNT(*) FROM post_like l WHERE l.post_id=p.id AND l.is_active=1) AS like_count, "
            + "(SELECT COUNT(*) FROM comment c WHERE c.post_id=p.id AND c.deleted_at IS NULL AND c.status='VISIBLE') AS comment_count, "
            + "COALESCE((SELECT r.title FROM post_revision r WHERE r.id=p.published_revision_id), "
            + "(SELECT r.title FROM post_revision r WHERE r.post_id=p.id ORDER BY r.id DESC LIMIT 1)) AS title "
            + "FROM `post` p WHERE " + p.get("where") + " ORDER BY p.id DESC LIMIT #{limit} OFFSET #{offset}";
    }
    public String lock(Map<String,Object> p) { return "SELECT * FROM " + table(p) + " WHERE id=#{id} FOR UPDATE"; }
    @SuppressWarnings("unchecked")
    List<String> keys(Map<String,Object> p) {
        String table = (String) p.get("table"); table(p);
        List<String> keys = new ArrayList<>(((Map<String,Object>) p.get("row")).keySet());
        if (keys.isEmpty() || !COLUMNS.get(table).containsAll(keys)) throw new IllegalArgumentException("Unsupported column");
        return keys;
    }
    public String insert(Map<String,Object> p) {
        List<String> keys = keys(p);
        return "INSERT INTO " + table(p) + " (" + keys.stream().map(k -> "`" + k + "`").collect(Collectors.joining(",")) + ") VALUES (" + keys.stream().map(k -> "#{row." + k + "}").collect(Collectors.joining(",")) + ")";
    }
    public String update(Map<String,Object> p) {
        return "UPDATE " + table(p) + " SET " + keys(p).stream().map(k -> "`" + k + "`=#{row." + k + "}").collect(Collectors.joining(",")) + " WHERE id=#{id}";
    }
}
