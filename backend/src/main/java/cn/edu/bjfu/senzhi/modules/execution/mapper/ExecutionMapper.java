package cn.edu.bjfu.senzhi.modules.execution.mapper;

import java.util.List;
import java.util.Map;
import cn.edu.bjfu.senzhi.modules.execution.entity.ArrivalCheckRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.FieldExceptionRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.FieldExecutionRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.FlightRecordRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PositionRecordRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ExecutionMapper {
    Long selectActiveExecutionId(@Param("taskId") Long taskId, @Param("planId") Long planId);

    Long selectLatestExecutionId(@Param("taskId") Long taskId, @Param("planId") Long planId);

    Long selectExecutionStartedBy(@Param("executionId") Long executionId);

    int insertExecution(FieldExecutionRecord execution);

    List<FlightRecordRecord> selectFlightsByTaskId(@Param("taskId") Long taskId);

    Map<String, Object> selectFlightOwner(@Param("taskId") Long taskId, @Param("flightId") Long flightId);

    Map<String, Object> selectSubmissionOwner(@Param("taskId") Long taskId, @Param("submissionId") Long submissionId);

    Map<String, Object> selectSiteMediaOwner(@Param("taskId") Long taskId, @Param("siteId") Long siteId);

    List<Map<String, Object>> selectTaskMedia(@Param("taskId") Long taskId);

    List<Map<String, Object>> selectFlightMedia(@Param("taskId") Long taskId, @Param("flightId") Long flightId);

    int countTaskMedia(@Param("taskId") Long taskId, @Param("fileId") Long fileId);

    int insertFlightRecord(FlightRecordRecord flight);

    int insertPosition(PositionRecordRecord position);

    PositionRecordRecord selectPositionByIdAndExecution(@Param("positionId") Long positionId,
                                                        @Param("executionId") Long executionId);

    int insertArrivalCheck(ArrivalCheckRecord check);

    List<ArrivalCheckRecord> selectLatestArrivalChecksByExecutionId(@Param("executionId") Long executionId);

    int insertFieldException(FieldExceptionRecord exception);

    List<FieldExceptionRecord> selectExceptionsByExecutionId(@Param("executionId") Long executionId);

    FieldExceptionRecord selectExceptionByIdAndExecution(@Param("exceptionId") Long exceptionId,
                                                         @Param("executionId") Long executionId);

    int updateExceptionReview(@Param("exceptionId") Long exceptionId,
                              @Param("executionId") Long executionId,
                              @Param("reviewerId") Long reviewerId,
                              @Param("status") String status,
                              @Param("reviewNote") String reviewNote,
                              @Param("reviewedAt") java.time.LocalDateTime reviewedAt);

    // —— 成果提交与验收 ——

    int countSubmissionsByExecution(@Param("executionId") Long executionId);

    int insertSubmission(@Param("executionId") Long executionId,
                         @Param("submittedBy") Long submittedBy,
                         @Param("submissionNo") int submissionNo,
                         @Param("summary") String summary,
                         @Param("resultSnapshot") String resultSnapshot,
                         @Param("status") String status);

    List<Map<String, Object>> selectSubmissionsByTaskId(@Param("taskId") Long taskId);

    Map<String, Object> latestSubmissionByTaskId(@Param("taskId") Long taskId);

    int updateSubmissionStatus(@Param("id") Long id, @Param("status") String status);

    int insertAcceptance(@Param("submissionId") Long submissionId,
                         @Param("reviewerId") Long reviewerId,
                         @Param("decision") String decision,
                         @Param("opinion") String opinion,
                         @Param("checkSnapshot") String checkSnapshot);

    Map<String, Object> latestAcceptanceByTaskId(@Param("taskId") Long taskId);

    int closeExecution(@Param("executionId") Long executionId, @Param("summary") String summary);
}
