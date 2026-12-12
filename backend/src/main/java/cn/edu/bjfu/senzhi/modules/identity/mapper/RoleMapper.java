package cn.edu.bjfu.senzhi.modules.identity.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.*;

@Mapper
public interface RoleMapper {
    Long findIdByRoleCode(@Param("roleCode") String roleCode);

    int insertUserRole(
            @Param("userId") Long userId,
            @Param("roleId") Long roleId,
            @Param("grantedBy") Long grantedBy);

    boolean existsUserRole(
            @Param("userId") Long userId,
            @Param("roleCode") String roleCode);

    /** 撤销用户角色关联；角色编码不存在或用户未拥有时返回0。 */
    int deleteUserRole(
            @Param("userId") Long userId,
            @Param("roleCode") String roleCode);

    // 找到该用户具有的角色编码
    List<String> findRoleCodesByUserId(@Param("userId") Long userId);

}
