# 成员6计划草稿接口合同

状态：草稿持久化、GET/PUT、事务发布、发布历史和桌面/小程序页面已实现。`local,member6-demo` 下提供本地汇报适配器；组内真实身份、任务权限、锁定和绑定仍由组长接入，不能将本地演示标记为已完成共享联调。

## 已定业务边界

- 成员6维护task_plan、plan_site及计划发布版本；草稿不写field_task。
- 成员5的TaskService提供上下文、计划绑定和受控状态变更；AssignmentService处理人员响应。
- 同一后端调用Service。成员6不调用TaskMapper，不通过本机HTTP替代内部服务。
- 微信小程序与桌面复用Java接口，操作者取Session，不接受前端userId或role授予权限。

`GET /api/execution/tasks/{taskId}/context` 返回服务端任务号、执行方式、日期、状态、当前计划和可信WGS84任务边界，供计划地图展示及初始快照生成。计划页面绘制的样点、样线、无人机巡查区、起降点均保存为GeoJSON；小程序用本地示意图，不加载在线底图。

## 查询与保存

GET /api/execution/tasks/{taskId}/plan：查询当前DRAFT及点位，无草稿时返回空结构。
PUT /api/execution/tasks/{taskId}/plan：首次保存lockVersion=0；已存在草稿必须匹配当前版本，成功递增；冲突409。

后端由PlanDraftMapper/PlanDraftService维护task_plan和plan_site；保存处于同一Spring事务内，先比较并递增lock_version，再替换本版全部点位。首次草稿利用数据库唯一约束避免并发建立多份草稿；版本号按该任务历史版本递增。数据库外键、JSON列和点位约束均保留。PlanAccessPort适配时还需检查任务状态是否允许编辑草稿。
PlanAccessPort是成员1/5身份与任务范围校验的接入点；当前没有真实实现，因此local配置下GET/PUT在检查数据库前失败关闭并返回503，scaffold配置不注册数据库业务接口。接入后必须从服务端会话取身份，并由成员5检查任务访问范围；不能为了本地演示替换成请求体userId/role。

桌面编辑页：`web/src/views/execution/TaskPlanView.vue`；小程序源码页：`mobile/pages/modules/execution/tasks/plan.vue`。两端可绘制并编辑样点/样线、无人机巡查区和起降点。登录会话与CSRF仍由待确认的公共层提供；小程序源码未通过HBuilderX编译或真机定位验证。

## 无人机草稿字段（组内待确认）

页面当前将无人机计划编辑为 `requirements.drone`，建议结构如下；这是成员6本地草稿约定，尚未由成员1/5或组长确认：

~~~json
{
  "enabled": true,
  "imageRequirements": {}
}
~~~

`surveyArea`和起降点可暂缺，符合草稿未完成状态；字段有值时页面与后端校验GeoJSON类型、经纬度范围，Polygon后端还检查坐标环闭合。任务边界包含关系、自交等拓扑有效性仍需发布时校验。`imageRequirements`仅校验为JSON对象，照片规格/数量需组内确定；当前不宣称已满足影像采集标准。无人机功能不接飞控。

保存请求字段与Java模型SavePlanDraftRequest一致：

~~~json
{
  "lockVersion": 0,
  "areaSnapshot": {},
  "requirements": {},
  "taskSnapshot": {},
  "sites": []
}
~~~

三份JSON必须是对象。草稿可暂缺发布必需内容；点位一旦保存须满足自身表约束。
发布时重新从成员5服务获取可信任务、人员与区域数据，不信任客户端快照作为授权证据。

点位字段：code（最长40）、name（最长120）、siteType（POINT/LINE）、orderNo（非负）、geometry、
mustVisit、arrivalRadiusM、maxAccuracyM、minPhotos（0—20）、minAudio（非负）、instructions。
Point坐标为[经度,纬度]；LineString至少两个坐标；均为WGS84。POINT半径30—300米且精度阈值大于0；
LINE的mustVisit必须为false。同版code唯一。发布时由服务端使用可信任务边界校验范围及几何拓扑。

无草稿响应data：

~~~json
{
  "taskId": "1001",
  "planId": null,
  "versionNo": null,
  "lockVersion": 0,
  "status": null,
  "areaSnapshot": {},
  "requirements": {},
  "taskSnapshot": {},
  "sites": [],
  "updatedAt": null
}
~~~

已有草稿的status为DRAFT，planId为字符串，versionNo为业务版本，updatedAt带时区；
站点返回siteId及上述点位字段。外层复用ApiResponse，所有业务ID为字符串。

## 后续发布动作

POST /api/execution/tasks/{taskId}/plan/publish：请求须带lockVersion；其余字段以服务端草稿和可信上下文为准。
GET /api/execution/tasks/{taskId}/plan-versions：按版本倒序读取已发布版本列表。
GET /api/execution/tasks/{taskId}/plan-versions/{planId}：检查任务与版本归属，读取发布快照和点位，历史只读。

发布服务已按一个事务实现：锁任务 → 读取可信上下文 → 检查版本与完整性 → 冻结计划和点位 →
TaskService.bindPublishedPlan → 提交。任一步失败全部回滚。发布校验覆盖任务状态、时间区间、授权人员清单、计划几何有效性及任务边界包含关系。无人机影像规则当前仅要求非空JSON对象，详细字段仍待组内确认。真实发布尚不能联调，因为成员1/5端口适配器缺失。
任务同时最多一份草稿；版本号按历史版本递增；已发布内容不能覆盖。重开复制成新草稿并保留旧执行的状态协作仍未实现。

## 首次对接需确认

1. 成员5：getPlanningContext、任务锁定入口、bindPublishedPlan、transition的签名、状态前置条件及错误。
2. 成员1：Session中身份的统一取得方法、401/403处理、CSRF凭证、通知与历史服务。
3. 任务上下文与plan快照JSON结构，包含单位、区域版本、人员、任务边界、时间、执行方式。
4. 微信小程序由公共请求层维护Set-Cookie/Cookie及CSRF；不依赖小程序自动携带桌面Cookie。
5. 追加影像、原始定位留存及人工修正接口；架次开始/结束记录合同见`docs/api/execution-flights.md`。
6. 为发布和重开安排同一应用层事务入口，避免两个Service相互注入形成循环依赖。

建议HTTP：400参数、401未登录、403越权、404任务不存在、409状态/并发冲突；缺少跨模块适配器时503。
重开复制草稿、真实Session/CSRF、成员5任务状态协作和小程序真机验证仍待完成。功能1–3的本地演示说明见 `docs/execution/member6-demo.md`。
