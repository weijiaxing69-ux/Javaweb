package cn.edu.bjfu.senzhi.modules.execution.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ExecutionMapper {
    List<Map<String, Object>> selectAll(@Param("table") String table);

    Map<String, Object> selectById(@Param("table") String table, @Param("id") long id);

    int insert(@Param("table") String table,
               @Param("fields") List<Map<String, Object>> fields,
               @Param("data") Map<String, Object> data);

    int update(@Param("table") String table, @Param("id") long id,
               @Param("fields") List<Map<String, Object>> fields,
               @Param("data") Map<String, Object> data);

    int delete(@Param("table") String table, @Param("id") long id);

    Map<String, Object> selectExecutionForTask(@Param("taskId") long taskId, @Param("executionId") long executionId);

    Map<String, Object> selectSiteForPlan(@Param("planId") long planId, @Param("siteId") long siteId);

    Map<String, Object> selectLatestPositionForSite(@Param("executionId") long executionId, @Param("siteId") long siteId);

    int insertObservation(@Param("data") Map<String, Object> data);

    Map<String, Object> selectObservationById(@Param("id") long id);

    Map<String, Object> selectObservationContext(@Param("id") long id);

    List<Map<String, Object>> selectObservationsForExecution(@Param("executionId") long executionId);

    List<Map<String, Object>> selectObservationMedia(@Param("observationId") long observationId);

    Map<String, Object> selectFlightForTask(@Param("taskId") long taskId, @Param("flightId") long flightId);

    int insertFileRecord(@Param("data") Map<String, Object> data);

    Map<String, Object> selectSampleBySha256(@Param("sha256") String sha256);

    int insertSpeciesSample(@Param("data") Map<String, Object> data);

    int insertObservationSample(@Param("observationId") long observationId, @Param("sampleId") long sampleId);

    int insertFileRelation(@Param("fileId") long fileId, @Param("targetType") String targetType,
                           @Param("targetId") long targetId, @Param("usageCode") String usageCode);

    Map<String, Object> selectFileRecord(@Param("fileId") long fileId);

    List<Map<String, Object>> selectFlightMedia(@Param("flightId") long flightId);

    Map<String, Object> selectObservationForUpdate(@Param("observationId") long observationId,
                                                   @Param("userId") long userId);

    int updateObservation(@Param("data") Map<String, Object> data);
}
