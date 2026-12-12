package cn.edu.bjfu.senzhi.modules.recognition.security;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 读取成员1登录账号的数据，避免信任 Session 中过期的角色快照。 */
@Mapper
public interface SessionAccountMapper {
    Map<String, Object> user(@Param("id") Long id);

    List<String> roles(@Param("id") Long id);

    int activeMembership(@Param("userId") Long userId, @Param("organizationId") Long organizationId);
}
