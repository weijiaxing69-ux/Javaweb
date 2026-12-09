package cn.edu.bjfu.senzhi.modules.execution.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DemoTaskMapper {
    Long selectUserIdForRole(@Param("username") String username, @Param("roleCode") String roleCode);
}
