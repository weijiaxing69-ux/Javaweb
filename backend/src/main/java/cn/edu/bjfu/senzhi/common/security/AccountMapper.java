package cn.edu.bjfu.senzhi.common.security;
import java.util.*;
import org.apache.ibatis.annotations.*;
/**
 * 登录相关的 MyBatis Mapper：按 ID/用户名查用户，以及查角色编码。
 * 用户行映射为 UserAccount 实体，不再返回 Map。
 */
@Mapper
public interface AccountMapper {
    @Select("SELECT * FROM sys_user WHERE id=#{id} AND deleted_at IS NULL")
    UserAccount user(@Param("id") long id);
    @Select("SELECT * FROM sys_user WHERE username=#{username} AND deleted_at IS NULL")
    UserAccount userByName(@Param("username") String username);
    @Select("SELECT r.role_code FROM sys_user_role ur JOIN sys_role r ON r.id=ur.role_id WHERE ur.user_id=#{id}")
    List<String> roles(@Param("id") long id);
}
