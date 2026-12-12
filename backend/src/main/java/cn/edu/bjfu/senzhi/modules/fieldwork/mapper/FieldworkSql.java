package cn.edu.bjfu.senzhi.modules.fieldwork.mapper;

import java.util.*;

public class FieldworkSql {
    public static final Map<String,Set<String>> COLUMNS = new LinkedHashMap<>();
    static {
        register("organization", "name description status created_by deleted_at");
        register("org_member", "organization_id user_id duty status joined_at");
        register("project", "organization_id manager_id name description status deleted_at");
        register("project_work_area", "project_id work_area_id");
        register("work_area", "organization_id manager_id name habitat admin_region center_longitude center_latitude status boundary_version boundary deleted_at");
        register("subarea", "work_area_id manager_id code name boundary boundary_version status deleted_at");
        register("field_task", "project_id work_area_id subarea_id leader_id target_species_id task_no name method priority starts_at ends_at objective status current_plan_id deleted_at");
        register("task_assignee", "task_id user_id accept_status responded_at reason");
    }
    static void register(String table,String fields) { COLUMNS.put(table,Set.of(fields.split(" "))); }
    public static String table(Map<String,Object> p) {
        String table=(String)p.get("table");
        if(!COLUMNS.containsKey(table)) throw new IllegalArgumentException("Unsupported table");
        return "`"+table+"`";
    }
    @SuppressWarnings("unchecked")
    public static List<String> keys(Map<String,Object> p) {
        String table=(String)p.get("table"); table(p);
        List<String> keys=new ArrayList<>(((Map<String,Object>)p.get("row")).keySet());
        if(keys.isEmpty() || !COLUMNS.get(table).containsAll(keys)) throw new IllegalArgumentException("Unsupported column");
        return keys;
    }

}
