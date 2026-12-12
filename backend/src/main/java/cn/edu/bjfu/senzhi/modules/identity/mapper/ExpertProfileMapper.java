package cn.edu.bjfu.senzhi.modules.identity.mapper;

import cn.edu.bjfu.senzhi.modules.identity.entity.ExpertProfile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ExpertProfileMapper {

    ExpertProfile findByUserId(@Param("userId") Long userId);

    /**
     * 保存审核通过后的专家资料。
     */
    int insert(ExpertProfile profile);

    /**
     * 更新用户已有的专家资料，支持退回或拒绝后重新申请并获批。
     */
    int update(ExpertProfile profile);
}
