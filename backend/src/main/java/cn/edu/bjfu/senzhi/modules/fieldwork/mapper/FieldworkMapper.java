package cn.edu.bjfu.senzhi.modules.fieldwork.mapper;

import java.util.*;
import org.apache.ibatis.annotations.*;

/** SQL identifiers are supplied only by FieldworkSql's closed resource registry. */
@Mapper
public interface FieldworkMapper {
    @Select("SELECT * FROM subarea WHERE work_area_id=#{id} AND deleted_at IS NULL ORDER BY id FOR UPDATE")
    List<Map<String,Object>> lockSubareas(long id);
    @Select("SELECT * FROM org_member WHERE organization_id=#{id} ORDER BY id FOR UPDATE")
    List<Map<String,Object>> lockMembers(long id);
    @Select("SELECT COUNT(*) FROM field_task t JOIN project p ON p.id=t.project_id WHERE t.work_area_id=#{area} AND t.deleted_at IS NULL AND p.deleted_at IS NULL AND (#{manager}=TRUE OR EXISTS(SELECT 1 FROM task_assignee a WHERE a.task_id=t.id AND a.user_id=#{user}))")
    long areaTaskCount(@Param("area") long area,@Param("user") long user,@Param("manager") boolean manager);
    @Select("SELECT id,version_no,status,lock_version FROM task_plan WHERE task_id=#{id} AND status='DRAFT'")
    Map<String,Object> draftSummary(long id);
    @Delete("DELETE FROM task_assignee WHERE id=#{id}")
    int removeAssignment(long id);
    @Delete("DELETE FROM project_work_area WHERE id=#{id}")
    int removeProjectArea(long id);
    @SelectProvider(type=FieldworkSql.class, method="lock")
    Map<String,Object> lock(@Param("table") String table,@Param("id") long id);
    @Select("SELECT id FROM species WHERE id=#{id} AND deleted_at IS NULL AND review_status='APPROVED'")
    Long species(long id);
    @Select("<script>SELECT DISTINCT u.id,u.username,u.display_name FROM sys_user u LEFT JOIN org_member m ON m.user_id=u.id AND m.status='ACTIVE' WHERE u.deleted_at IS NULL AND u.status='ACTIVE' AND (u.username=#{keyword} OR <choose><when test='admin'>1=1</when><when test='orgs.size > 0'>m.organization_id IN <foreach collection='orgs' item='org' open='(' separator=',' close=')'>#{org}</foreach></when><otherwise>1=0</otherwise></choose>) ORDER BY u.id LIMIT 100</script>")
    List<Map<String,Object>> users(@Param("keyword") String keyword,@Param("admin") boolean admin,@Param("orgs") List<Long> orgs);
    @SelectProvider(type=FieldworkSql.class, method="select")
    List<Map<String,Object>> select(@Param("table") String table, @Param("where") String where,
        @Param("args") Map<String,Object> args, @Param("limit") int limit, @Param("offset") int offset);
    @SelectProvider(type=FieldworkSql.class, method="count")
    long count(@Param("table") String table, @Param("where") String where, @Param("args") Map<String,Object> args);
    @InsertProvider(type=FieldworkSql.class, method="insert")
    @Options(useGeneratedKeys=true, keyProperty="row.id")
    int insert(@Param("table") String table, @Param("row") Map<String,Object> row);
    @UpdateProvider(type=FieldworkSql.class, method="update")
    int update(@Param("table") String table, @Param("id") long id, @Param("row") Map<String,Object> row);
    @Select("SELECT * FROM sys_user WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> user(long id);
    @Select("SELECT * FROM sys_user WHERE username=#{username} AND deleted_at IS NULL")
    Map<String,Object> userByName(String username);
    @Select("SELECT r.role_code FROM sys_user_role ur JOIN sys_role r ON r.id=ur.role_id WHERE ur.user_id=#{id}")
    List<String> roles(long id);
    @Select("SELECT * FROM field_task WHERE id=#{id} FOR UPDATE")
    Map<String,Object> lockTask(long id);
    @Select("SELECT id FROM task_plan WHERE id=#{planId} AND task_id=#{taskId} AND status='PUBLISHED'")
    Long publishedPlan(@Param("taskId") long taskId,@Param("planId") long planId);
    @Insert("INSERT INTO business_history(target_type,target_id,actor_id,actor_role,from_state,to_state,reason,before_snapshot,after_snapshot) VALUES(#{type},#{id},#{actor},#{role},#{before},#{after},#{reason},#{oldJson},#{newJson})")
    void history(Map<String,Object> row);
}
