# 成员6现场执行与无人机架次接口

## 接口

- `POST /api/execution/tasks/{taskId}/start`：对已发布计划开始一次执行，返回执行批次。
- `GET /api/execution/tasks/{taskId}/flights`：按任务读取全部历史架次。
- `POST /api/execution/tasks/{taskId}/flights`：登记一条已完成的无人机架次。

开始执行不接受请求体中的用户、计划或执行方式。服务端从会话获取操作者，并从成员5的任务服务取当前任务状态、方式、计划版本；只允许已发布计划和 `PENDING_START` 任务。成员6在同一事务内创建 `field_execution`，再通过成员5 `TaskService` 将任务推进为 `RUNNING`。

架次写入只接受架次编号、开始/结束时间、现场说明和异常说明。执行批次、操作人、任务归属从服务端上下文确定。时间为无时区本地日期时间，按 `Asia/Shanghai` 写入数据库；结束时间不能早于开始时间。数据库约束保证同一执行批次内架次编号唯一。

~~~json
{
  "flightNo": "F01",
  "startedAt": "2026-12-02T14:00:00",
  "endedAt": "2026-12-02T14:30:00",
  "description": "完成北侧巡查区影像采集",
  "exceptionNote": null
}
~~~

## 成员5接入合同

`TaskExecutionPort` 的实现必须委托成员5的 `TaskService`，并加入调用方事务：

- `lockTaskForStart` 锁定任务，校验会话操作者已获准开始并返回可信执行方式、状态和当前已发布计划。
- `transitionTaskToRunning` 用同一个事务执行状态转换。
- `requireCanReadExecution` 检查任务范围后返回可信任务上下文。
- `lockTaskForFlightRecording` 锁定任务并确认任务处于 `RUNNING`、执行方式为 `DRONE`、当前操作者是获准执行人。

没有成员1/5端口实现时，接口失败关闭并返回503；端口实现抛错时，执行记录或架次记录均回滚。页面可访问，但不能伪造操作者或绕过任务状态。

## 边界

- 当前只登记飞行完成后的架次，不包含实时飞控或飞行遥测。
- 照片/原始影像上传与架次关联依赖成员7文件业务关联服务，尚未接入。
- 任务重开与复制计划后的多执行批次由成员5状态规则协作；同一计划版本按数据库唯一约束只能建一条执行批次。
