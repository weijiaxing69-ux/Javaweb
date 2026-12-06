-- 重置成员6本地演示任务的计划和执行记录，保留演示用户、单位、项目、作业区与任务。
-- 仅可在本地演示库使用；执行前确认 task_id 9001 是 DEMO-DRONE-9001。

START TRANSACTION;

UPDATE field_task
SET current_plan_id = NULL, status = 'DRAFT'
WHERE id = 9001 AND task_no = 'DEMO-DRONE-9001';

DELETE FROM field_exception
WHERE execution_id IN (SELECT id FROM field_execution WHERE task_id = 9001);

DELETE FROM arrival_check
WHERE execution_id IN (SELECT id FROM field_execution WHERE task_id = 9001);

DELETE FROM flight_record
WHERE execution_id IN (SELECT id FROM field_execution WHERE task_id = 9001);

DELETE FROM position_record
WHERE execution_id IN (SELECT id FROM field_execution WHERE task_id = 9001);

DELETE FROM field_execution WHERE task_id = 9001;

DELETE FROM plan_site
WHERE plan_id IN (SELECT id FROM task_plan WHERE task_id = 9001);

DELETE FROM task_plan WHERE task_id = 9001;

COMMIT;
