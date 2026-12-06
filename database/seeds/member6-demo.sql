-- 本地成员6汇报演示数据，只能在已完成 schema 初始化的独立开发库中执行。
-- 固定 9001 编号供 member6-demo profile 使用；若任一表已占用这些编号，请勿执行。
-- 账号不含可登录密码，仅用于满足业务外键；身份由 Member6DemoTaskAdapter 本地提供。

START TRANSACTION;

INSERT INTO sys_user (id, username, password_hash, display_name, status)
VALUES (9001, 'member6-demo', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '成员6演示用户', 'ACTIVE');

INSERT INTO organization (id, name, description, status, created_by)
VALUES (9001, '成员6本地演示单位', '仅用于本地汇报演示。', 'ACTIVE', 9001);

INSERT INTO org_member (organization_id, user_id, duty, status, joined_at)
VALUES (9001, 9001, 'MANAGER', 'ACTIVE', NOW(3));

INSERT INTO project (id, organization_id, manager_id, name, description, status)
VALUES (9001, 9001, 9001, '无人机巡查演示项目', '成员6功能1至3演示项目。', 'ACTIVE');

INSERT INTO work_area (id, organization_id, manager_id, name, habitat, admin_region,
                       center_longitude, center_latitude, status, boundary_version, boundary)
VALUES (9001, 9001, 9001, '林缘演示作业区', '林缘与灌丛', '北京市海淀区',
        116.3050000, 40.0050000, 'ACTIVE', 1,
        CAST('{"type":"Polygon","coordinates":[[[116.3000,40.0000],[116.3100,40.0000],[116.3100,40.0100],[116.3000,40.0100],[116.3000,40.0000]]]}' AS JSON));

INSERT INTO project_work_area (project_id, work_area_id)
VALUES (9001, 9001);

INSERT INTO field_task (id, project_id, work_area_id, leader_id, task_no, name, method,
                        priority, starts_at, ends_at, objective, status)
VALUES (9001, 9001, 9001, 9001, 'DEMO-DRONE-9001', '林缘无人机巡查演示任务', 'DRONE',
        'NORMAL', DATE_SUB(NOW(3), INTERVAL 1 HOUR), DATE_ADD(NOW(3), INTERVAL 7 DAY),
        '演示计划发布、任务执行、GPS到点核验、现场例外和无人机架次记录。', 'DRAFT');

INSERT INTO task_assignee (task_id, user_id, accept_status, responded_at)
VALUES (9001, 9001, 'ACCEPTED', NOW(3));

COMMIT;
