# 成员5实现与联调

本模块维护 organization、org_member、project、project_work_area、work_area、subarea、field_task、task_assignee 八张表。后端入口为 controller/FieldworkController.java，资源字段由 mapper/FieldworkSql.java 的封闭白名单定义，所有值使用 MyBatis 参数绑定。业务规则、权限及事务在 service/ 中；桌面、移动共用接口。

## 启动与账号

1. 新库先按 database/schema/ 的三个编号脚本导入；已有库不要重跑基础表脚本。
2. 在数据库 senzhi 中执行 database/seeds/05_fieldwork_demo.sql。它添加有明确前缀的演示账号、两个单位、两个项目、三个作业区、两个分区、四个草稿任务及分派，坐标全部为构造测试数据。重复执行不覆盖用户口令和已有业务修改。
3. 复制 application-local.example.yml 为 application-local.yml 并配置本机连接；该文件被 Git 忽略。senzhi.fieldwork.enabled=true 开启模块。后端以 local profile 启动，默认 scaffold 无数据库且不开放本模块接口。
4. Platform 根目录：`mvn -pl backend spring-boot:run -Dspring-boot.run.profiles=local`；web 目录：`npm ci`、`npm run dev`。打开 http://127.0.0.1:5173/fieldwork 。
5. 本机已配置本地连接；数据库应用账号仅获 senzhi 的 SELECT/INSERT/UPDATE/DELETE 权限。

演示账号密码均为 `123456`，数据库保存 BCrypt 哈希：

| 账号 | 身份 |
| --- | --- |
| fw_admin | 超级管理员 |
| fw_manager_a | A单位管理者 |
| fw_worker_a | A单位作业人员 |
| fw_manager_b | B单位管理者 |
| fw_worker_b | B单位作业人员 |
| fw_user | 无单位的普通注册用户 |

## 登录衔接成员1

已统一到成员1规范：POST `/api/identity/auth/login` 登录，GET `/api/identity/auth/me` 读取用户，POST `/api/identity/auth/logout` 退出。返回用户字段为 id、username、displayName、email、roleCodes。

GET `/api/fieldwork/session` 仅查询单位权限范围及 csrfToken，不再提供 POST/DELETE 登录和退出。业务写请求仍携带 X-CSRF-Token；先获取作业范围即可取得令牌。

统一 Session 用户键为 LOGIN_USER_ID（Long），authVersion 为字符串，csrfToken 为随机令牌。保留 Session 轮换、账号/授权版本校验、登录限流、单位成员关系检查和操作审计。正式合并成员1 AuthController 时，应删除本分支同路径 SessionController，避免重复映射，并将其中审计迁到唯一登录入口。模块不独立实现注册、重置密码或专家认证。

## 成员6调用合同

同一后端调用 Java Service，不能调用本机HTTP或直接修改 TaskMapper：

- `TaskService.getPlanningContext(taskId)`：返回 task、organizationId、project、workArea、subarea、assignees、coordinateSystem。边界为 WGS84，保留区域版本和 currentPlanId。当前用户必须能读取任务。
- `TaskService.bindPublishedPlan(taskId, planId)`：在成员6发布事务中调用。核验管理权限、任务草稿状态、计划属于本任务且为 PUBLISHED、至少一名有效执行人员；绑定当前计划，进入 PENDING_ACCEPT，重置接收状态、保存历史并通知人员。成员6负责计划空间和材料校验。
- `AssignmentService.respond(taskId, accept, reason)`：成员6接收/拒收接口调用。仅当前受派人员在待接收状态操作，全部接受后进入 PENDING_START；拒收需原因并通知负责人。
- `TaskService.transition(taskId, next, reason)`：仅供成员6内部流程调用。允许 PENDING_START→RUNNING、RUNNING/NEEDS_CORRECTION→PENDING_REVIEW、PENDING_REVIEW→COMPLETED/NEEDS_CORRECTION；地面任务的必到点全部核验通过且没有待处理例外时，也允许负责人从 RUNNING 直接验收为 COMPLETED。开始/提交核对执行人，验收变化核对单位管理者。
- 成员6实现 `PlanDraftPort.prepareDraftFromPublished(taskId, publishedPlanId, actorId)` 并注册为 Spring Bean。成员5 TaskService.reopen 在同一事务中调用该端口生成新草稿，然后将任务置为 DRAFT；现已在execution中提供ReopenPlanAdapter默认实现，复制原快照及计划点生成新草稿，旧计划与执行记录不修改；若以后显式禁用适配器且没有其他实现，则返回409并保持原状态。无发布历史的已取消任务可直接重开。

这些方法使用 REQUIRED 事务传播。发布、接收、执行、提交、验收的业务入口应组织同一事务，成员6不能在独立新事务中提前提交。内部状态变更方法没有任意改状态的公开API。任务普通PATCH拒绝status/currentPlanId/计划字段；发布后的任务不能普通编辑，变更执行人员先重开计划。

## 资源与字段

公开JSON使用camelCase，ID使用字符串，时间使用带偏移的ISO8601。时间统一转换为上海时区入库。列表参数 page（从1）、pageSize（1至100）、keyword、status，以及对应 organizationId/projectId/workAreaId/taskId。任务另支持scope=assigned。

| 资源 | 可写字段 |
| --- | --- |
| organizations | name、description、status；仅系统管理员维护 |
| members | organizationId、userId、duty、status、joinedAt；账号和单位建成后不能换绑，删除表示停用 |
| projects | organizationId、managerId、name、description、status、workAreaIds；区域必须同单位，有任务历史的关联不能移除 |
| work-areas | organizationId、managerId、name、habitat、adminRegion、centerLongitude、centerLatitude、boundary、status；修改边界还需boundaryVersion |
| subareas | workAreaId、managerId、code、name、boundary、status；边界修改需boundaryVersion，面积重叠需confirmOverlap=true明确确认 |
| tasks | projectId、workAreaId、subareaId、leaderId、targetSpeciesId、taskNo、name、method、priority、startsAt、endsAt、objective；仅草稿可编辑 |

区域负责人、项目负责人和执行人员必须为本单位有效成员。边界支持无孔洞的GeoJSON Polygon或带radiusMeters的Point；检查闭合、非零面积、自交、坐标范围、父区域完全包含及分区重叠。当前区域变化不修改已发布计划历史。圆形范围校验使用128段近似多边形，极区和超大圆不支持。

## HTTP接口

资源公共接口：GET/POST `/api/fieldwork/{resource}`；GET/PATCH/DELETE `/api/fieldwork/{resource}/{id}`。task_assignee仅通过分派服务写入，查询资源名assignments；项目区域关联查询名project-work-areas。

- POST `/{resource}/batch-delete`，请求 `{"ids":["1","2"]}`；逐记录独立事务，返回 successCount 和 failures。保留历史、拒绝破坏关联。日志与历史均真实入库。
- GET `/lookups/users?keyword=完整账号`：本单位人员，或精确账号查找，返回安全的编号和姓名等字段。
- GET/POST `/organizations/{organizationId}/members`。
- PATCH `/work-areas/{id}/boundary`：仅boundary、boundaryVersion。
- GET `/tasks/{id}/planning-context`。
- POST `/tasks/{id}/assign`：`{"userIds":["3"],"reason":"安排调查"}`。
- POST `/tasks/{id}/cancel`、`/reopen`：`{"reason":"具体原因"}`。

请求成功返回 `{code:"OK",message:"success",data:...}`，列表data为items/total/page/pageSize。参数400、未登录401、无权403、不存在404、冲突409、登录限流429。异常响应不暴露SQL或口令。

## 两端代码与检查

- 桌面：web/src/views/fieldwork/FieldworkView.vue、BoundaryEditor.vue、schema.js，web/src/api/fieldwork/index.js。五资源各四条路由，加成员页和地图页，共22条业务路由，另有工作台入口。列表包含复选、当前页全选、分页、筛选、删除部分失败及空状态。详情返回保留当前资源筛选。
- 移动：mobile/components/fieldwork/ 的共享组件，mobile/pages/modules/fieldwork/ 的22条业务页面及入口，已登记pages.json。HBuilderX导入mobile；真机API主机在mobile/config/env.js中改为电脑局域网IP，后端SERVER_ADDRESS改为0.0.0.0。设备地图显示使用GCJ02，入库前转换WGS84；手工GeoJSON始终WGS84。地图SDK密钥、AppID、定位权限须按目标平台配置。
- Java：`mvn -pl backend test`；六项单元检查涉及空间边界、自交、凹多边形越界、相邻分区、标识符白名单和未接入计划服务时的重开保护。
- 数据库和HTTP：`python tools/fieldwork_smoke.py`，需本地后端与演示数据，覆盖20项权限、边界、任务与事务操作，保留审计历史。
- 桌面浏览器：`node tools/fieldwork_ui_check.cjs`（需playwright，工具默认本机Chrome路径），检查列表、创建项目、地图、360/390宽度和运行时错误。
- 移动源码：`node tools/fieldwork_mobile_check.cjs`，编译25个Vue文件、检查页面登记/引用/坐标转换。此检查不能替代HBuilderX打包和真机定位、地图及Cookie会话验证。

## 尚需外部模块或环境验证

统一登录、公共日志与通知已经接入；已发布任务重开通过execution适配器实际生成新版本草稿和独立计划点。成员6的完整计划编辑、发布、现场执行、提交和验收仍属于成员6，不在成员5本次补齐范围。移动端本轮不改动，其目标App/小程序打包、SDK、定位和Session仍需另行验证。


## 2026年12月3日桌面和后端补齐

- 地图克隆改用可序列化快照，修复已有边界重绘异常；支持重绘取消恢复、矩形、圆形和顶点拖拽。
- 保存先使用锁定读取取得当前行和版本；父区域及兄弟分区也使用当前锁定读取，防止MySQL一致性快照绕过版本和重叠校验。
- 作业区列表和详情提供当前权限内taskCount，点击进入带workAreaId筛选的任务列表；也可按区域查看分区。
- 身份、CSRF、操作日志及通知统一调用common服务，桌面走/api/identity/auth/login；GET fieldwork/session仅追加单位范围。通知预览支持未读和标已读。
- ReopenPlanAdapter在execution目录维护计划写入，事务中复制快照与计划点；TaskService负责状态、日志与权限，已存在草稿则整体拒绝，不覆盖历史。
- 回归：tools/fieldwork_completion_check.py新增11项真实数据库/HTTP检查；tools/fieldwork_completion_ui.cjs新增8项界面操作检查；原20项基础接口回归继续保留。测试结果分别写入runtime/fieldwork-completion-result.json和runtime/completion-ui/result.json。
- Windows安装包版本更新为1.1.0；不改变现有数据库或演示账号，无新增表或字段。
