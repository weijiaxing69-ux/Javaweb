# 成员6功能 1–3 汇报演示

## 本地启动

1. 确认本地 MySQL 已导入 `database/schema/01_基础表.sql`、`02_只读视图.sql` 和 `03_基础角色种子.sql`，且 `backend/src/main/resources/application-local.yml` 已配置好本机数据库连接。
2. 在这个独立开发库中执行一次 `database/seeds/member6-demo.sql`。脚本会创建编号为 `9001` 的用户占位、无人机演示任务和作业区；如果这些表已经占用 ID 9001，请先检查库，不要导入。
3. 在 Platform 根目录启动后端：

   ```powershell
   .\scripts\dev\Start-Backend.ps1 -Member6Demo
   ```

4. 另开终端启动桌面端：

   ```powershell
   .\scripts\dev\Start-Web.ps1
   ```

   浏览器打开 `http://localhost:5173/execution`，任务编号默认是 `9001`。

## 演示顺序

1. **功能1：计划草稿与发布。** 打开任务计划，点“填入演示计划”，讲解任务边界、必到样点、照片要求和版本锁，然后保存并发布。桌面端可在示意图中绘制样点、样线、无人机巡查区和起降点。
2. **功能2：无人机巡查与架次记录。** 进入现场执行并开始任务；再进入无人机架次，登记架次编号、起止时间、现场说明和异常说明，随后在历史列表中展示记录。
3. **功能3：GPS 到点核验与例外。** 返回现场执行页，选择“填入演示坐标”，保存并核验，展示服务端给出的任务范围、到点距离、定位精度和通过结果；可再提交天气/无法到点例外并批准或拒绝。

演示坐标只为室内汇报提供可重复数据，`TEST` 来源只在本地 `member6-demo` profile 放行。微信小程序现场页另提供 `uni.getLocation` 获取设备 GPS；定位需要真实 AppID、微信隐私用途配置和真机权限。

再次演示前，在本地演示库执行 `database/seeds/reset-member6-demo.sql`，再重新发布计划并开始执行。该脚本会删除任务 9001 的计划点、版本、执行、定位、核验、例外和架次记录。

## 集成边界

`Member6DemoTaskAdapter` 只在 `local,member6-demo` profile 提供固定用户和任务上下文。共享联调时由组长实现 `CurrentActorPort`、`PlanAccessPort`、`PlanPublicationPort`、`TaskExecutionPort` 和 `TaskPlanningContextPort`，并将成员5的任务状态、锁定、任务边界、人员分派与授权接到这些端口。不要在共享或生产配置启用 `member6-demo`。

本阶段包含 1–3；成果提交、验收和统计（后续功能）未包含在本次汇报实现。
