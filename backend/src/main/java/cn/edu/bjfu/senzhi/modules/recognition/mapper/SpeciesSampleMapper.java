package cn.edu.bjfu.senzhi.modules.recognition.mapper;

import cn.edu.bjfu.senzhi.modules.recognition.entity.SpeciesSample;
import cn.edu.bjfu.senzhi.modules.recognition.service.SampleCriteria;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SpeciesSampleMapper {

    int insert(SpeciesSample sample);

    SpeciesSample findById(Long id);

    SpeciesSample findByContentSha256(String sha256);

    boolean existsApprovedPublicSampleByFileId(Long fileId);

    List<SpeciesSample> findPage(@Param("criteria") SampleCriteria criteria, @Param("limit") long limit);

    long count(@Param("criteria") SampleCriteria criteria);

    int update(SpeciesSample sample);

    int softDelete(Long id);

    long countObservationLinks(Long sampleId);
}
