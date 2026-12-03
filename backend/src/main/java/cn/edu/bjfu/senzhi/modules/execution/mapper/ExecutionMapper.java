package cn.edu.bjfu.senzhi.modules.execution.mapper;

import java.util.List;
import cn.edu.bjfu.senzhi.modules.execution.entity.FieldExecutionRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.FlightRecordRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ExecutionMapper {
    Long selectActiveExecutionId(@Param("taskId") Long taskId, @Param("planId") Long planId);

    int insertExecution(FieldExecutionRecord execution);

    List<FlightRecordRecord> selectFlightsByTaskId(@Param("taskId") Long taskId);

    int insertFlightRecord(FlightRecordRecord flight);
}
