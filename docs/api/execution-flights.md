# 成员6现场执行与无人机架次接口

## 接口

- `POST /api/execution/tasks/{taskId}/start`：对已发布计划开始一次执行，返回执行批次。
- `GET /api/execution/tasks/{taskId}/progress`：读取当前计划点、到达核验结果与必到点进度。
- `POST /api/execution/tasks/{taskId}/positions`：保存一次定位证据；可选绑定一个POINT样点并核验到达。
- `GET /api/execution/tasks/{taskId}/exceptions`：读取当前执行批次的现场例外申请。
- `POST /api/execution/tasks/{taskId}/exceptions`：提交现场例外申请。
- `POST /api/execution/tasks/{taskId}/exceptions/{exceptionId}/review`：负责人批准或拒绝待处理申请。
- `GET /api/execution/tasks/{taskId}/flights`：按任务读取全部历史架次。
- `POST /api/execution/tasks/{taskId}/flights`：登记一条已完成的无人机架次。

开始执行不接受请求体中的用户、计划或执行方式。服务端从会话获取操作者，并从成员5的任务服务取当前任务状态、方式、计划版本；只允许已发布计划和 `PENDING_START` 任务。成员6在同一事务内创建 `field_execution`，再通过成员5 `TaskService` 将任务推进为 `RUNNING`。

架次写入只接受架次编号、开始/结束时间、现场说明和异常说明。执行批次、操作人、任务归属从服务端上下文确定。时间为无时区本地日期时间，按 `Asia/Shanghai` 写入数据库；结束时间不能早于开始时间。数据库约束保证同一执行批次内架次编号唯一。

## 定位与例外

`POST /positions` 请求示例：

~~~json
{
  "longitude": 116.305,
  "latitude": 40.005,
  "measuredAt": "2026-12-06T09:00:00+08:00",
  "accuracyM": 8,
  "source": "GPS",
  "siteId": "3001",
  "originalPayload": {"coordinateSystem":"WGS84"}
}
~~~

定位记录由服务端填入执行批次、当前用户和 `WGS84` 坐标系。提供 `siteId` 时，仅允许当前发布计划中的POINT样点；服务端用发布版任务边界、样点到达半径和精度阈值判定 `PASSED/FAILED`。不传 `siteId` 时只保存定位证据，不生成到点核验。`TEST` 来源仅在显式 `member6-demo` profile 下接受；真实任务使用 `GPS` 或可信系统定位来源。

例外申请字段为 `siteId`、`positionId`、`exceptionType`、`reason`、`waiveArrival`、`waiveMaterial`。`exceptionType` 支持 `ARRIVAL_BLOCKED`、`SITE_UNREACHABLE`、`WEATHER`、`MATERIAL_SHORTAGE`、`OTHER`。申请人、执行批次和初始 `PENDING` 状态由服务端填入。处理请求为 `{"decision":"APPROVED|REJECTED","reviewNote":"处理依据"}`；只允许处理本执行中的待处理申请，审批人权限由任务端口校验。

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
- `lockTaskForPositionRecording` 锁定任务并确认操作者获准执行且任务处于 `RUNNING`。
- `lockTaskForExceptionSubmission` 锁定任务并确认操作者可提交现场例外。
- `requireCanReviewExceptions` 检查例外审批权限。

没有成员1/5端口实现时，接口失败关闭并返回503；端口实现抛错时，执行记录或架次记录均回滚。页面可访问，但不能伪造操作者或绕过任务状态。

## 边界

- 当前只登记飞行完成后的架次，不包含实时飞控或飞行遥测。
- GPS与例外由成员6保存证据；任务分派、登录身份和审批权限仍由共享任务/身份服务适配。
- 照片/原始影像上传与架次关联依赖成员7文件业务关联服务，尚未接入。
- 任务重开与复制计划后的多执行批次由成员5状态规则协作；同一计划版本按数据库唯一约束只能建一条执行批次。
