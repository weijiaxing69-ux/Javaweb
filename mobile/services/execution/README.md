# 计划与现场执行接口

`plan.js` 用 `/api/execution/records/task_plan` 和 `/plan_site` 做草稿、版本及计划点读写。

`flights.js` 使用通用记录 CRUD 保存 `field_execution`、`position_record`、`arrival_check`、`field_exception`、`flight_record`，并使用专用观察记录和媒体上传路由保存现场观察、照片与音频。每个请求都由 `services/request.js` 建立或复用服务端 Session，并携带 CSRF Token。

服务端没有旧版 `/api/execution/tasks/{id}/context`、`/start`、`/positions`、`/flights` 与 `/exceptions` 路由。移动端通过计划与执行记录组合当前页面需要的数据；定位距离和区域判断目前属于演示端计算。
