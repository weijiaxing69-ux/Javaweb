package cn.edu.bjfu.senzhi.modules.execution.mapper;

import java.util.List;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanDraftRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PlanDraftMapper {
    PlanDraftRecord selectDraftByTaskId(@Param("taskId") Long taskId);

    PlanDraftRecord selectDraftById(@Param("planId") Long planId);

    PlanDraftRecord selectPublishedVersion(@Param("taskId") Long taskId,
                                           @Param("planId") Long planId);

    List<PlanDraftRecord> selectPublishedVersions(@Param("taskId") Long taskId);

    int selectNextVersionNo(@Param("taskId") Long taskId);

    int insertDraft(PlanDraftRecord draft);

    int updateDraftContent(@Param("planId") Long planId,
                           @Param("expectedLockVersion") Integer expectedLockVersion,
                           @Param("areaSnapshot") String areaSnapshot,
                           @Param("requirements") String requirements,
                           @Param("taskSnapshot") String taskSnapshot);

    int publishDraft(@Param("taskId") Long taskId,
                     @Param("planId") Long planId,
                     @Param("expectedLockVersion") Integer expectedLockVersion,
                     @Param("publishedBy") Long publishedBy,
                     @Param("publishedAt") java.time.LocalDateTime publishedAt,
                     @Param("areaSnapshot") String areaSnapshot,
                     @Param("taskSnapshot") String taskSnapshot);

    int deleteDraftSites(@Param("planId") Long planId);

    int insertSite(PlanSiteRecord site);

    List<PlanSiteRecord> selectSitesByPlanId(@Param("planId") Long planId);
}
