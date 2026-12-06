package cn.edu.bjfu.senzhi.modules.execution.mapper;

import java.util.List;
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

    int insertExecution(FieldExecutionRecord execution);

    List<FlightRecordRecord> selectFlightsByTaskId(@Param("taskId") Long taskId);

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
}
