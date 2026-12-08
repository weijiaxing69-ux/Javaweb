# 公共登录身份

`SessionIdentity` 负责：

- BCrypt 密码校验、登录失败限流、Session 轮换。
- 每次请求校验账号状态和 `auth_version`。
- 生成并校验 CSRF token。

`AccountMapper` 读取用户、角色和权限版本，用户行映射为 `UserAccount` 实体；`SessionView` 是登录接口的强类型响应。知识模块通过 `/api/knowledge/session` 登录/查询/退出，业务 Controller 在写操作前调用 `identity.csrf(request)`。
