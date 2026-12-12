package cn.edu.bjfu.senzhi.modules.identity.mapper;

import cn.edu.bjfu.senzhi.modules.identity.entity.ExpertApplication;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ExpertApplicationMapper {

    // 查询当前用户下一次申请的批次号
    Integer findNextApplicationNo(@Param("userId") Long userId);

    // 插入一条专家认证申请
    int insert(ExpertApplication application);

    // 查询当前用户最近提交的一次申请
    ExpertApplication findLatestByUserId(@Param("userId") Long userId);

    // 根据申请 ID 查询审核所需的申请详情
    ExpertApplication findById(@Param("id") Long id);

    // 查询所有待审核申请
    List<ExpertApplication> findPendingApplications();

    // 更新申请审核结果
    int review(
            @Param("id") Long id,
            @Param("reviewerId") Long reviewerId,
            @Param("decision") String decision,
            @Param("reviewNote") String reviewNote);
}
