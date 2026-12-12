package cn.edu.bjfu.senzhi.modules.community.mapper;

import java.util.*;
import org.apache.ibatis.annotations.*;

/** 社区模块持久层。表名与列名由 CommunitySql 封闭白名单约束。 */
@Mapper
public interface CommunityMapper {

    List<Map<String,Object>> select(@Param("table") String table, @Param("where") String where,
        @Param("args") Map<String,Object> args, @Param("limit") int limit, @Param("offset") int offset);

    long count(@Param("table") String table, @Param("where") String where, @Param("args") Map<String,Object> args);

    List<Map<String,Object>> selectPostSummaries(@Param("where") String where,
        @Param("args") Map<String,Object> args, @Param("limit") int limit, @Param("offset") int offset);

    Map<String,Object> lock(@Param("table") String table, @Param("id") long id);

    int insert(@Param("table") String table, @Param("row") Map<String,Object> row);

    int update(@Param("table") String table, @Param("id") long id, @Param("row") Map<String,Object> row);

    // —— 业务专用查询 ——

    Map<String,Object> post(long id);

    Map<String,Object> lockPost(long id);

    Map<String,Object> revision(long id);

    Map<String,Object> lockRevision(long id);

    long revisionCount(long postId);

    Map<String,Object> like(@Param("postId") long postId, @Param("userId") long userId);

    long likeCount(long postId);

    long commentCount(long postId);

    Map<String,Object> expertProfile(long userId);

    Map<String,Object> lockExpertProfile(long userId);

    long applicationCount(long userId);

    Map<String,Object> lockQuestion(long id);

    Map<String,Object> user(long id);

    List<Map<String,Object>> usersByIds(@Param("ids") List<Long> ids);

    /** 专家档案编号对应的账号显示名，用于专家问题的分派信息。 */
    List<Map<String,Object>> expertNames(@Param("ids") List<Long> ids);

    List<String> roles(long id);

    Long roleId(String code);

    Map<String,Object> userRole(@Param("userId") long userId, @Param("roleId") long roleId);

    int grantRole(@Param("userId") long userId, @Param("roleId") long roleId, @Param("grantedBy") long grantedBy);

    int bumpAuthVersion(long userId);

    Map<String,Object> species(long id);

    // —— 内容治理扩展：敏感词 + SimHash 相似检测 ——

    /** 读取启用中的敏感词库（word + level），供 AC 自动机构建。 */
    List<Map<String,Object>> sensitiveWords();

    /** 读取其它已公开帖子的 SimHash 指纹与标题，供汉明距离近似重复检测（排除自身）。 */
    List<Map<String,Object>> publishedSimhashes(long id);

    /** 待审核的帖子版本，审核页直接选择，不用手填版本编号。 */
    List<Map<String,Object>> pendingPostRevisions();

    Map<String,Object> observation(long id);

    Map<String,Object> identifyTask(long id);

    // 通知与历史（复用公共 PlatformEventMapper / business_history）

    void history(Map<String,Object> row);

    // 专家申请证明附件（file_relation 归成员1维护，这里按合同写入 target_type=EXPERT_APPLICATION）
    int linkFile(@Param("fileId") long fileId, @Param("targetId") long targetId, @Param("usageCode") String usageCode);
}
