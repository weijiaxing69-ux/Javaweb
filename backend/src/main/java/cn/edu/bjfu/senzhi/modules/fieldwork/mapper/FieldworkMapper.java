package cn.edu.bjfu.senzhi.modules.fieldwork.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FieldworkMapper {
    Map<String, Object> selectActor(@Param("username") String username);
    Map<String, Object> selectActorById(@Param("userId") long userId);
    Map<String, Object> selectManagerOrganization(@Param("userId") long userId);
    Map<String, Object> selectOrganizationOverview(@Param("organizationId") long organizationId);
    List<Map<String, Object>> selectOrganizations();
    List<Map<String, Object>> selectManagerCandidates();
    List<Map<String, Object>> selectMembers(@Param("organizationId") long organizationId);
    List<Map<String, Object>> selectMemberCandidates(@Param("organizationId") long organizationId);
    List<Map<String, Object>> selectProjects(@Param("organizationId") long organizationId);
    List<Map<String, Object>> selectWorkAreas(@Param("organizationId") long organizationId);
    List<Map<String, Object>> selectWorkAreasPage(@Param("organizationId") long organizationId,
                                                   @Param("query") String query,
                                                   @Param("offset") int offset,
                                                   @Param("pageSize") int pageSize);
    int countWorkAreas(@Param("organizationId") long organizationId, @Param("query") String query);
    Map<String, Object> selectWorkArea(@Param("workAreaId") long workAreaId,
                                       @Param("organizationId") long organizationId);
    List<Map<String, Object>> selectWorkAreaVersions(@Param("workAreaId") long workAreaId,
                                                      @Param("organizationId") long organizationId);
    int insertWorkArea(@Param("organizationId") long organizationId, @Param("managerId") long managerId,
                       @Param("name") String name, @Param("habitat") String habitat,
                       @Param("keySpecies") String keySpecies, @Param("adminRegion") String adminRegion,
                       @Param("centerLongitude") java.math.BigDecimal centerLongitude,
                       @Param("centerLatitude") java.math.BigDecimal centerLatitude,
                       @Param("measuredAt") java.time.LocalDateTime measuredAt,
                       @Param("accuracyM") java.math.BigDecimal accuracyM,
                       @Param("sourceReason") String sourceReason,
                       @Param("centerSource") String centerSource, @Param("shapeType") String shapeType,
                       @Param("radiusM") java.math.BigDecimal radiusM, @Param("boundary") String boundary);
    int updateWorkArea(@Param("organizationId") long organizationId, @Param("workAreaId") long workAreaId,
                       @Param("managerId") long managerId, @Param("name") String name,
                       @Param("habitat") String habitat, @Param("keySpecies") String keySpecies,
                       @Param("adminRegion") String adminRegion,
                       @Param("centerLongitude") java.math.BigDecimal centerLongitude,
                       @Param("centerLatitude") java.math.BigDecimal centerLatitude,
                       @Param("measuredAt") java.time.LocalDateTime measuredAt,
                       @Param("accuracyM") java.math.BigDecimal accuracyM,
                       @Param("sourceReason") String sourceReason,
                       @Param("centerSource") String centerSource, @Param("shapeType") String shapeType,
                       @Param("radiusM") java.math.BigDecimal radiusM,
                       @Param("boundaryVersion") int boundaryVersion, @Param("boundary") String boundary);
    int insertWorkAreaBoundaryVersion(@Param("workAreaId") long workAreaId,
                                      @Param("versionNo") int versionNo,
                                      @Param("centerLongitude") java.math.BigDecimal centerLongitude,
                                      @Param("centerLatitude") java.math.BigDecimal centerLatitude,
                                      @Param("measuredAt") java.time.LocalDateTime measuredAt,
                                      @Param("accuracyM") java.math.BigDecimal accuracyM,
                                      @Param("sourceReason") String sourceReason,
                                      @Param("source") String source, @Param("shapeType") String shapeType,
                                      @Param("radiusM") java.math.BigDecimal radiusM,
                                      @Param("boundary") String boundary, @Param("createdBy") long createdBy);
    int updateWorkAreaStatus(@Param("organizationId") long organizationId,
                             @Param("workAreaId") long workAreaId, @Param("status") String status);
    int countWorkAreaHistory(@Param("workAreaId") long workAreaId);
    int countProjectWorkAreaLinks(@Param("workAreaId") long workAreaId);
    int softDeleteWorkArea(@Param("organizationId") long organizationId, @Param("workAreaId") long workAreaId);
    List<Long> selectOrganizationMemberIds(@Param("organizationId") long organizationId,
                                          @Param("userIds") List<Long> userIds);
    List<Long> selectOrganizationWorkerIds(@Param("organizationId") long organizationId,
                                           @Param("userIds") List<Long> userIds);
    List<Long> selectOrganizationWorkAreaIds(@Param("organizationId") long organizationId,
                                            @Param("workAreaIds") List<Long> workAreaIds);
    List<Long> selectOrganizationWorkAreaIdsIncludingDisabled(@Param("organizationId") long organizationId,
                                                               @Param("workAreaIds") List<Long> workAreaIds);
    int countManagerRole(@Param("userId") long userId);
    int countActiveMembership(@Param("userId") long userId);
    int countOrganization(@Param("organizationId") long organizationId);
    int countWorkerCandidate(@Param("userId") long userId);
    int countProjectInOrganization(@Param("projectId") long projectId,
                                   @Param("organizationId") long organizationId);
    int countMemberInOrganization(@Param("organizationId") long organizationId, @Param("userId") long userId);
    int countManagerInOrganization(@Param("organizationId") long organizationId, @Param("userId") long userId);
    int countWorkAreaInOrganization(@Param("organizationId") long organizationId, @Param("workAreaId") long workAreaId);
    int insertOrganization(@Param("name") String name, @Param("description") String description,
                           @Param("createdBy") long createdBy);
    Long selectLastInsertId();
    int insertOrganizationManager(@Param("organizationId") long organizationId, @Param("userId") long userId);
    int insertOrganizationMember(@Param("organizationId") long organizationId, @Param("userId") long userId,
                                 @Param("duty") String duty);
    int updateMemberStatus(@Param("organizationId") long organizationId, @Param("userId") long userId,
                           @Param("status") String status);
    int updateOrganizationStatus(@Param("organizationId") long organizationId, @Param("status") String status);
    int insertProject(@Param("organizationId") long organizationId, @Param("managerId") long managerId,
                      @Param("name") String name, @Param("description") String description);
    int updateProject(@Param("organizationId") long organizationId, @Param("projectId") long projectId,
                      @Param("managerId") long managerId, @Param("name") String name,
                      @Param("description") String description);
    int disableProjectMembers(@Param("projectId") long projectId);
    int upsertProjectMember(@Param("projectId") long projectId, @Param("userId") long userId);
    int deleteProjectAreas(@Param("projectId") long projectId);
    int insertProjectArea(@Param("projectId") long projectId, @Param("workAreaId") long workAreaId);
    int archiveProject(@Param("organizationId") long organizationId, @Param("projectId") long projectId);
}
