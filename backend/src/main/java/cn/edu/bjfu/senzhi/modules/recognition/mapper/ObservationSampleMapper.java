package cn.edu.bjfu.senzhi.modules.recognition.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ObservationSampleMapper {

    int insert(@Param("observationId") long observationId, @Param("sampleId") long sampleId);

    int deleteByObservationId(long observationId);

    List<Long> listSampleIds(long observationId);
}
