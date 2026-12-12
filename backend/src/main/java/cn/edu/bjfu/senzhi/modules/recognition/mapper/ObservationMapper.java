package cn.edu.bjfu.senzhi.modules.recognition.mapper;

import cn.edu.bjfu.senzhi.modules.recognition.entity.Observation;
import cn.edu.bjfu.senzhi.modules.recognition.criteria.ObservationCriteria;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ObservationMapper {

    int insert(Observation observation);

    Observation findById(Long id);

    List<Observation> findPage(
            @Param("criteria") ObservationCriteria criteria,
            @Param("limit") long limit);

    long count(@Param("criteria") ObservationCriteria criteria);

    int update(Observation observation);

    int updateStatus(
            @Param("id") Long id,
            @Param("recorderId") Long recorderId,
            @Param("expected") String expected,
            @Param("target") String target);

    int softDelete(@Param("id") Long id, @Param("recorderId") Long recorderId);
}
