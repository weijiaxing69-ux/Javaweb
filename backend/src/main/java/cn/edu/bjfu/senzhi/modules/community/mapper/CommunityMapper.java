package cn.edu.bjfu.senzhi.modules.community.mapper;

import java.util.*;
import org.apache.ibatis.annotations.*;

/** 社区模块持久层。表名与列名由 CommunitySql 封闭白名单约束。 */
@Mapper
public interface CommunityMapper {

    @SelectProvider(type=CommunitySql.class, method="select")
    List<Map<String,Object>> select(@Param("table") String table, @Param("where") String where,
        @Param("args") Map<String,Object> args, @Param("limit") int limit, @Param("offset") int offset);

    @SelectProvider(type=CommunitySql.class, method="count")
    long count(@Param("table") String table, @Param("where") String where, @Param("args") Map<String,Object> args);

    @SelectProvider(type=CommunitySql.class, method="selectPostSummaries")
    List<Map<String,Object>> selectPostSummaries(@Param("where") String where,
        @Param("args") Map<String,Object> args, @Param("limit") int limit, @Param("offset") int offset);

    @SelectProvider(type=CommunitySql.class, method="lock")
    Map<String,Object> lock(@Param("table") String table, @Param("id") long id);

    @InsertProvider(type=CommunitySql.class, method="insert")
    @Options(useGeneratedKeys=true, keyProperty="row.id")
    int insert(@Param("table") String table, @Param("row") Map<String,Object> row);

    @UpdateProvider(type=CommunitySql.class, method="update")
    int update(@Param("table") String table, @Param("id") long id, @Param("row") Map<String,Object> row);

    // —— 业务专用查询 ——

    @Select("SELECT * FROM post WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> post(long id);

    @Select("SELECT * FROM post WHERE id=#{id} AND deleted_at IS NULL FOR UPDATE")
    Map<String,Object> lockPost(long id);

    @Select("SELECT * FROM post_revision WHERE id=#{id}")
    Map<String,Object> revision(long id);

    @Select("SELECT * FROM post_revision WHERE id=#{id} FOR UPDATE")
    Map<String,Object> lockRevision(long id);

    @Select("SELECT COUNT(*) FROM post_revision WHERE post_id=#{postId}")
    long revisionCount(long postId);

    @Select("SELECT * FROM post_like WHERE post_id=#{postId} AND user_id=#{userId}")
    Map<String,Object> like(@Param("postId") long postId, @Param("userId") long userId);

    @Select("SELECT COUNT(*) FROM post_like WHERE post_id=#{postId} AND is_active=1")
    long likeCount(long postId);

    @Select("SELECT COUNT(*) FROM comment WHERE post_id=#{postId} AND deleted_at IS NULL AND status='VISIBLE'")
    long commentCount(long postId);

    @Select("SELECT * FROM expert_profile WHERE user_id=#{userId} AND deleted_at IS NULL")
    Map<String,Object> expertProfile(long userId);

    @Select("SELECT * FROM expert_profile WHERE user_id=#{userId} AND deleted_at IS NULL FOR UPDATE")
    Map<String,Object> lockExpertProfile(long userId);

    @Select("SELECT COUNT(*) FROM expert_application WHERE user_id=#{userId} AND deleted_at IS NULL")
    long applicationCount(long userId);

    @Select("SELECT * FROM expert_question WHERE id=#{id} AND deleted_at IS NULL FOR UPDATE")
    Map<String,Object> lockQuestion(long id);

    @Select("SELECT * FROM sys_user WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> user(long id);

    @Select("<script>SELECT id, display_name FROM sys_user WHERE id IN <foreach collection='ids' item='i' open='(' separator=',' close=')'>#{i}</foreach> AND deleted_at IS NULL</script>")
    List<Map<String,Object>> usersByIds(@Param("ids") List<Long> ids);

    @Select("SELECT r.role_code FROM sys_user_role ur JOIN sys_role r ON r.id=ur.role_id WHERE ur.user_id=#{id}")
    List<String> roles(long id);

    @Select("SELECT id FROM sys_role WHERE role_code=#{code}")
    Long roleId(String code);

    @Select("SELECT * FROM sys_user_role WHERE user_id=#{userId} AND role_id=#{roleId}")
    Map<String,Object> userRole(@Param("userId") long userId, @Param("roleId") long roleId);

    @Insert("INSERT INTO sys_user_role(user_id,role_id,granted_by,granted_at) VALUES(#{userId},#{roleId},#{grantedBy},NOW(3))")
    int grantRole(@Param("userId") long userId, @Param("roleId") long roleId, @Param("grantedBy") long grantedBy);

    @Update("UPDATE sys_user SET auth_version=auth_version+1 WHERE id=#{userId}")
    int bumpAuthVersion(long userId);

    @Select("SELECT * FROM species WHERE id=#{id} AND deleted_at IS NULL AND review_status='APPROVED'")
    Map<String,Object> species(long id);

    // —— 内容治理扩展：敏感词 + SimHash 相似检测 ——

    /** 读取启用中的敏感词库（word + level），供 AC 自动机构建。 */
    @Select("SELECT word, level FROM sensitive_word WHERE enabled=1")
    List<Map<String,Object>> sensitiveWords();

    /** 读取其它已公开帖子的 SimHash 指纹与标题，供汉明距离近似重复检测（排除自身）。 */
    @Select("SELECT p.id, p.simhash, COALESCE((SELECT r.title FROM post_revision r WHERE r.id=p.published_revision_id), "
        + "(SELECT r.title FROM post_revision r WHERE r.post_id=p.id ORDER BY r.id DESC LIMIT 1)) AS title "
        + "FROM post p WHERE p.id<>#{id} AND p.deleted_at IS NULL AND p.status='PUBLISHED' AND p.simhash IS NOT NULL")
    List<Map<String,Object>> publishedSimhashes(long id);

    @Select("SELECT * FROM observation WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> observation(long id);

    @Select("SELECT * FROM identify_task WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> identifyTask(long id);

    // 通知与历史（复用公共 PlatformEventMapper / business_history）

    @Insert("INSERT INTO business_history(target_type,target_id,actor_id,actor_role,from_state,to_state,reason,before_snapshot,after_snapshot) VALUES(#{type},#{id},#{actor},#{role},#{before},#{after},#{reason},#{oldJson},#{newJson})")
    void history(Map<String,Object> row);

    // 专家申请证明附件（file_relation 归成员1维护，这里按合同写入 target_type=EXPERT_APPLICATION）
    @Insert("INSERT INTO file_relation(file_id,target_type,target_id,usage_code) VALUES(#{fileId},'EXPERT_APPLICATION',#{targetId},#{usageCode})")
    int linkFile(@Param("fileId") long fileId, @Param("targetId") long targetId, @Param("usageCode") String usageCode);
}
