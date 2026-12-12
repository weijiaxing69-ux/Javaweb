package cn.edu.bjfu.senzhi.modules.recognition.mapper;

import cn.edu.bjfu.senzhi.modules.recognition.entity.IdentifyTask;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IdentifyTaskMapper {
    int insert(IdentifyTask task);
    int finish(
            @Param("taskId") Long taskId,
            @Param("status") String status,
            @Param("failureReason") String failureReason);
    IdentifyTask findOwned(
            @Param("taskId") Long taskId,
            @Param("userId") Long userId);
    List<IdentifyTask> findRecentByUser(
            @Param("userId") Long userId,
            @Param("limit") int limit);
}
