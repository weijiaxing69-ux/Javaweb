package cn.edu.bjfu.senzhi.modules.recognition.mapper;

import cn.edu.bjfu.senzhi.modules.recognition.entity.SpeciesSample;
import cn.edu.bjfu.senzhi.modules.recognition.criteria.SampleCriteria;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SpeciesSampleMapper {

    int insert(SpeciesSample sample);

    SpeciesSample findById(Long id);

    SpeciesSample findByContentSha256(String sha256);

    boolean existsApprovedPublicSampleByFileId(Long fileId);

    /** 同单位可见的样本，用于放行本单位成员读取文件内容（列表缩略图/详情预览）。 */
    boolean existsOrgSampleByFileIdAndOrganization(@Param("fileId") long fileId, @Param("organizationId") long organizationId);

    List<SpeciesSample> findPage(@Param("criteria") SampleCriteria criteria, @Param("limit") long limit);

    long count(@Param("criteria") SampleCriteria criteria);

    int update(SpeciesSample sample);

    int softDelete(Long id);

    long countObservationLinks(Long sampleId);

    /** 批量取物种中文名，供样本/观察列表展示，避免前端只显示物种编号。 */
    List<Map<String, Object>> findSpeciesNames(@Param("ids") List<Long> ids);
}
