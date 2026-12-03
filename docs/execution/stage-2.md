# 成员6第二阶段：计划草稿持久化与编辑页

本阶段按完成条件推进，不按日历日期验收。

## 已完成

- 新增task_plan/plan_site的MyBatis Mapper和XML。JSON快照与GeoJSON作为JSON列持久化，读取时转成API JSON对象。
- 新增计划草稿Service和GET/PUT接口。首次保存创建草稿和版本；后续按lockVersion比较并递增，在一个事务内替换计划点。版本冲突返回409，已发布记录不接受草稿更新。
- 业务ID以字符串返回。无草稿时返回合同约定的空结构。没有登录/任务授权适配器时，服务端返回503并停止读写。
- 新增桌面页 `/execution/tasks/:taskId/plan` 和微信小程序页 `pages/modules/execution/tasks/plan`，支持编辑计划点、GeoJSON、快照JSON及保存状态。
- DTO/校验、Service并发行为和真实MySQL JSON列/外键/事务写入均有测试。

## 实测

执行 `scripts/dev/Build-Backend.ps1 -DatabaseChecks`：14项测试通过，0失败、0错误、0跳过。两个数据库集成用例在测试事务内创建任务依赖、保存并更新草稿，事务结束后回滚；数据库未留下测试用户或任务。执行 `scripts/dev/Start-Web.ps1 -Build`：Vue/Vite生产构建通过。

## 仍需组内接入

- 成员1确认Session当前身份、CSRF、未登录/越权错误格式；微信小程序会话凭证由公共请求层统一管理。
- 成员5确认任务上下文、读写范围、任务锁定与事务入口；为PlanAccessPort接入真实授权检查。
- 为计划发布接入区域/人员可信上下文，验证计划范围、时间、点位和无人机规则，发布后冻结快照并调用成员5绑定任务状态。
- 小程序AppID、HBuilderX/微信开发者工具和真机尚未提供或验证；当前页面只通过源码登记检查。

本阶段没有实现地图绘制、发布、历史版本、任务列表、GPS、架次上传或成果验收。下一阶段的完成标准是身份和任务范围接入后，GET/PUT在授权任务上可读写，并能证明匿名、越权和并发写入都按合同处理。
