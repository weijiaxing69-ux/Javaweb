package cn.edu.bjfu.senzhi.modules.execution.mapper;
import java.util.*;
import org.apache.ibatis.annotations.*;
@Mapper
public interface ReopenPlanMapper {
    @Select("SELECT t.*,p.organization_id FROM field_task t JOIN project p ON p.id=t.project_id JOIN organization o ON o.id=p.organization_id WHERE t.id=#{id} AND t.deleted_at IS NULL AND p.deleted_at IS NULL AND o.deleted_at IS NULL AND o.status='ACTIVE' FOR UPDATE") Map<String,Object> task(long id);
    @Select("SELECT COUNT(*) FROM org_member WHERE organization_id=#{org} AND user_id=#{user} AND duty='MANAGER' AND status='ACTIVE'") long manages(@Param("org") long org,@Param("user") long user);
    @Select("SELECT * FROM task_plan WHERE id=#{id} FOR UPDATE") Map<String,Object> plan(long id);
    @Select("SELECT id FROM task_plan WHERE task_id=#{id} AND status='DRAFT' FOR UPDATE") Long draft(long id);
    @Select("SELECT COALESCE(MAX(version_no),0)+1 FROM task_plan WHERE task_id=#{id}") int nextVersion(long id);
    @Insert("INSERT INTO task_plan(task_id,status,version_no,area_snapshot,requirements,task_snapshot) VALUES(#{taskId},'DRAFT',#{version},#{area},#{requirements},#{snapshot})")
    @Options(useGeneratedKeys=true,keyProperty="id") void insertDraft(Map<String,Object> row);
    @Insert("INSERT INTO plan_site(plan_id,code,name,site_type,order_no,geometry,must_visit,arrival_radius_m,max_accuracy_m,min_photos,min_audio,instructions) SELECT #{next},code,name,site_type,order_no,geometry,must_visit,arrival_radius_m,max_accuracy_m,min_photos,min_audio,instructions FROM plan_site WHERE plan_id=#{old}") int copySites(@Param("old") long old,@Param("next") long next);
}
