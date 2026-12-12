package cn.edu.bjfu.senzhi.modules.recognition.mapper;

import cn.edu.bjfu.senzhi.modules.recognition.entity.IdentifyResult;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IdentifyResultMapper {
    int insert(IdentifyResult result);
    List<IdentifyResult> findByTaskId(@Param("taskId") Long taskId);
}
