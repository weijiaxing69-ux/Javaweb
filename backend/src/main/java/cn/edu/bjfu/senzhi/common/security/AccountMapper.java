package cn.edu.bjfu.senzhi.common.security;
import java.util.*;
import org.apache.ibatis.annotations.*;
@Mapper
public interface AccountMapper {
    @Select("SELECT * FROM sys_user WHERE id=#{id} AND deleted_at IS NULL") Map<String,Object> user(long id);
    @Select("SELECT * FROM sys_user WHERE username=#{username} AND deleted_at IS NULL") Map<String,Object> userByName(String username);
    @Select("SELECT r.role_code FROM sys_user_role ur JOIN sys_role r ON r.id=ur.role_id WHERE ur.user_id=#{id}") List<String> roles(long id);
}
