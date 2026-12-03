package cn.edu.bjfu.senzhi.modules.knowledge.mapper;

import java.util.*;
import java.util.stream.Collectors;

/** SQL identifiers are supplied only by this closed knowledge-table registry. */
public class KnowledgeSql {
    public static final Map<String,Set<String>> COLUMNS = new LinkedHashMap<>();
    static {
        register("taxon", "parent_id name_zh scientific_name rank_code source sort_no deleted_at");
        register("species", "taxon_id name_zh scientific_name category habitat morphology introduction source protection_level review_status maintainer_id deleted_at");
        register("article", "author_id title body source status deleted_at");
        register("knowledge_entity", "entity_type name description source species_id observation_id article_id deleted_at");
        register("knowledge_relation", "subject_id predicate object_id source review_status deleted_at");
        register("favorite", "user_id species_id is_active");
        register("chat_session", "user_id title deleted_at");
        register("chat_message", "session_id message_type content answer_mode");
        register("answer_reference", "message_id entity_id note");
    }
    static void register(String table,String fields) { COLUMNS.put(table,Set.of(fields.split(" "))); }
    static String table(Map<String,Object> p) {
        String table=(String)p.get("table");
        if(!COLUMNS.containsKey(table)) throw new IllegalArgumentException("Unsupported knowledge table");
        return "`"+table+"`";
    }
    public String select(Map<String,Object> p) {
        Object order=p.get("order");
        String orderBy=order==null||order.toString().isBlank()?"id DESC":order.toString();
        return "SELECT * FROM "+table(p)+" WHERE "+p.get("where")+" ORDER BY "+orderBy+" LIMIT #{limit} OFFSET #{offset}";
    }
    public String count(Map<String,Object> p) { return "SELECT COUNT(*) FROM "+table(p)+" WHERE "+p.get("where"); }
    public String lock(Map<String,Object> p) { return "SELECT * FROM "+table(p)+" WHERE id=#{id} FOR UPDATE"; }
    @SuppressWarnings("unchecked")
    List<String> keys(Map<String,Object> p) {
        String table=(String)p.get("table"); table(p);
        List<String> keys=new ArrayList<>(((Map<String,Object>)p.get("row")).keySet());
        if(keys.isEmpty() || !COLUMNS.get(table).containsAll(keys)) throw new IllegalArgumentException("Unsupported knowledge column");
        return keys;
    }
    public String insert(Map<String,Object> p) {
        List<String> keys=keys(p);
        return "INSERT INTO "+table(p)+" ("+keys.stream().map(k->"`"+k+"`").collect(Collectors.joining(","))+") VALUES ("+keys.stream().map(k->"#{row."+k+"}").collect(Collectors.joining(","))+")";
    }
    public String update(Map<String,Object> p) {
        return "UPDATE "+table(p)+" SET "+keys(p).stream().map(k->"`"+k+"`=#{row."+k+"}").collect(Collectors.joining(","))+" WHERE id=#{id}";
    }
}
