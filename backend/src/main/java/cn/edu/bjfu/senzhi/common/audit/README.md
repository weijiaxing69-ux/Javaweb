# 公共操作日志

`OperationAuditService` 统一写 `operation_log`：

- `success` / `batch` 参与业务事务，业务成功才落日志。
- `failure` 使用 `REQUIRES_NEW` 独立事务，业务回滚也能保留失败记录。
- 不保存请求体、口令或完整敏感坐标。
- `ApiErrors` 统一处理异常并调用失败日志；知识模块的 `business_history` 由 Service 记录变更前后快照。
