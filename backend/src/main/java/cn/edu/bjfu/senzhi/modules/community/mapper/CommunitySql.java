package cn.edu.bjfu.senzhi.modules.community.mapper;

import java.util.*;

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
        // closed_by / reopen_* / public_* 用于“关闭后重开与公开申请”，必须在这里登记才能动态更新。
        register("expert_question", "asker_id title background assigned_expert_id status is_public closed_by reopen_requested reopen_note public_requested public_note source_identify_id source_observation_id source_message_id deleted_at");
        register("expert_message", "question_id author_id message_type content");
        register("verification", "expert_user_id question_id observation_id identify_task_id conclusion concluded_species_id opinion");
    }
    static void register(String table, String fields) { COLUMNS.put(table, Set.of(fields.split(" "))); }
    public static String table(Map<String,Object> p) {
        String table = (String) p.get("table");
        if (!COLUMNS.containsKey(table)) throw new IllegalArgumentException("Unsupported table");
        return "`" + table + "`";
    }
    @SuppressWarnings("unchecked")
    public static List<String> keys(Map<String,Object> p) {
        String table = (String) p.get("table"); table(p);
        List<String> keys = new ArrayList<>(((Map<String,Object>) p.get("row")).keySet());
        if (keys.isEmpty() || !COLUMNS.get(table).containsAll(keys)) throw new IllegalArgumentException("Unsupported column");
        return keys;
    }

}
