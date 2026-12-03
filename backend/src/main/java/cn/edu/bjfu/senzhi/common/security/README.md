# 公共登录身份

SessionIdentity负责BCrypt登录、登录限流、Session轮换、账号状态/auth_version和CSRF校验。AccountMapper读取唯一用户及角色。identity/SessionController提供/api/identity/session和/api/identity/me；成员5通过FieldworkIdentity追加单位范围，不再维护独立登录实现。
