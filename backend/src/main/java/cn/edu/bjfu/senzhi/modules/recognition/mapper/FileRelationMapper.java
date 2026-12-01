package cn.edu.bjfu.senzhi.modules.recognition.mapper;

import cn.edu.bjfu.senzhi.modules.recognition.entity.FileRelation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FileRelationMapper {

    int insert(FileRelation relation);

    int delete(@Param("fileId") Long fileId,
               @Param("targetType") String targetType,
               @Param("targetId") Long targetId,
               @Param("usageCode") String usageCode);
}
