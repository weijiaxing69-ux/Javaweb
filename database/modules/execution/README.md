# 任务计划与执行闭环

负责人：成员6。负责task_plan、plan_site、field_execution、position_record、arrival_check、
field_exception、task_submission、task_acceptance、flight_record共9张表。

计划草稿和发布版本统一存task_plan；任务同时一份DRAFT；version_no是历史版本，
lock_version是并发版本。已发布计划与点位只读，重开生成新草稿，旧执行保留旧版本。
任务状态和current_plan_id通过成员5的受控Service更新，不直接调用TaskMapper。

已实现计划草稿保存、事务发布/历史读取骨架、执行批次开始、无人机架次读写Mapper与两端计划/架次页面。身份/任务范围适配器尚未接入；默认返回503并阻止写入。
计划接口见项目docs/api/execution-plan-draft.md，执行/架次接口见docs/api/execution-flights.md，阶段记录见docs/execution/stage-4.md和stage-5.md，实测记录见docs/execution/verification.json。
数据库变更提交增量SQL，初始化业务数据放seeds；原始GPS、例外和验收记录按历史规则保留。
