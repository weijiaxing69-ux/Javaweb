package cn.edu.bjfu.senzhi.modules.identity.vo;

import java.util.List;

/** 管理员查看用户时使用的安全视图，不包含密码哈希。 */
public record AdminUserVO(
        Long id,
        String username,
        String displayName,
        String email,
        String status,
        List<String> roleCodes) {
}
