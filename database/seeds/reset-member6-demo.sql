-- 清空成员6本地任务数据：任务、计划版本、执行记录、GPS、到达核验、例外、架次、提交与验收。
-- 保留 sys_user、organization、project、work_area 等身份和项目基础数据。
-- 只在成员6独立本地开发库执行；按负责人 ID 9001 选取任务。

START TRANSACTION;

UPDATE field_task
SET current_plan_id = NULL
WHERE leader_id = 9001;

DELETE FROM task_acceptance
WHERE submission_id IN (
  SELECT submission_id FROM (
    SELECT s.id AS submission_id
    FROM task_submission s
    INNER JOIN field_execution e ON e.id = s.execution_id
    INNER JOIN field_task t ON t.id = e.task_id
    WHERE t.leader_id = 9001
  ) matching_submissions
);

DELETE FROM task_submission
WHERE execution_id IN (
  SELECT execution_id FROM (
    SELECT e.id AS execution_id
    FROM field_execution e
    INNER JOIN field_task t ON t.id = e.task_id
    WHERE t.leader_id = 9001
  ) matching_executions
);

DELETE FROM field_exception
WHERE execution_id IN (
  SELECT execution_id FROM (
    SELECT e.id AS execution_id
    FROM field_execution e
    INNER JOIN field_task t ON t.id = e.task_id
    WHERE t.leader_id = 9001
  ) matching_executions
);

DELETE FROM arrival_check
WHERE execution_id IN (
  SELECT execution_id FROM (
    SELECT e.id AS execution_id
    FROM field_execution e
    INNER JOIN field_task t ON t.id = e.task_id
    WHERE t.leader_id = 9001
  ) matching_executions
);

DELETE FROM flight_record
WHERE execution_id IN (
  SELECT execution_id FROM (
    SELECT e.id AS execution_id
    FROM field_execution e
    INNER JOIN field_task t ON t.id = e.task_id
    WHERE t.leader_id = 9001
  ) matching_executions
);

DELETE FROM position_record
WHERE execution_id IN (
  SELECT execution_id FROM (
    SELECT e.id AS execution_id
    FROM field_execution e
    INNER JOIN field_task t ON t.id = e.task_id
    WHERE t.leader_id = 9001
  ) matching_executions
);

DELETE FROM field_execution
WHERE task_id IN (SELECT id FROM field_task WHERE leader_id = 9001);

DELETE FROM plan_site
WHERE plan_id IN (
  SELECT plan_id FROM (
    SELECT p.id AS plan_id
    FROM task_plan p
    INNER JOIN field_task t ON t.id = p.task_id
    WHERE t.leader_id = 9001
  ) matching_plans
);

DELETE FROM task_plan
WHERE task_id IN (SELECT id FROM field_task WHERE leader_id = 9001);

DELETE FROM task_assignee
WHERE task_id IN (SELECT id FROM field_task WHERE leader_id = 9001);

DELETE FROM field_task WHERE leader_id = 9001;

COMMIT;
