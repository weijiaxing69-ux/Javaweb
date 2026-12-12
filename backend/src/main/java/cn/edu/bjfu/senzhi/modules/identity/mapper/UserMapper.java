package cn.edu.bjfu.senzhi.modules.identity.mapper;

import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper // 写成一个接口 让User继承这个
public interface UserMapper {

    // 注册时检查账号；登录时查询用户。
    User findByUsername(@Param("username") String username);

    // 返回插入的记录数，并将生成的主键写回 user.id。
    int insert(User user);

    // TODO 通过id查询用户
    User findById(@Param("Id") Long id);

    /** 管理员查看用户列表；查询字段不包含密码哈希。 */
    java.util.List<User> findAllForAdministration();

    /** 查找邮箱是否已被另一个账号使用。 */
    User findByEmail(@Param("email") String email);

    /** 更新本人允许修改的资料字段。 */
    int updateProfile(
            @Param("userId") Long userId,
            @Param("displayName") String displayName,
            @Param("email") String email);

    /** 更新密码哈希，并递增授权版本使已有会话失效。 */
    int updatePasswordAndAuthVersion(
            @Param("userId") Long userId,
            @Param("passwordHash") String passwordHash);

    /** 更新账号状态；仅状态实际变化时递增授权版本。 */
    int updateStatusAndAuthVersion(
            @Param("userId") Long userId,
            @Param("status") String status);

    /** 角色关系发生变化时递增用户授权版本。 */
    int increaseAuthVersion(@Param("userId") Long userId);
}
