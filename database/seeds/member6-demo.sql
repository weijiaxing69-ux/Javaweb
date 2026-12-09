-- 成员6本地开发所需的账号、组织、项目和作业区基础记录。
-- 任务 ID 9001 由 member6-demo-catalog.sql 补充，供计划草稿模块关联。

START TRANSACTION;

INSERT INTO sys_user (id, username, password_hash, display_name, status)
VALUES (9001, 'member6-demo', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '成员6演示用户', 'ACTIVE');

INSERT INTO sys_user (id, username, password_hash, display_name, status)
VALUES (9002, 'member6-field-worker', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '外业执行人员', 'ACTIVE');

INSERT INTO organization (id, name, description, status, created_by)
VALUES (9001, '成员6本地演示单位', '仅用于本地汇报演示。', 'ACTIVE', 9001);

INSERT INTO org_member (organization_id, user_id, duty, status, joined_at)
VALUES (9001, 9001, 'MANAGER', 'ACTIVE', NOW(3));

INSERT INTO org_member (organization_id, user_id, duty, status, joined_at)
VALUES (9001, 9002, 'WORKER', 'ACTIVE', NOW(3));

INSERT INTO project (id, organization_id, manager_id, name, description, status)
VALUES (9001, 9001, 9001, '无人机巡查演示项目', '成员6功能1至3演示项目。', 'ACTIVE');

INSERT INTO work_area (id, organization_id, manager_id, name, habitat, admin_region,
                       center_longitude, center_latitude, status, boundary_version, boundary)
VALUES (9001, 9001, 9001, '林缘演示作业区', '林缘与灌丛', '北京市海淀区',
        116.3050000, 40.0050000, 'ACTIVE', 1,
        CAST('{"type":"Polygon","coordinates":[[[116.3000,40.0000],[116.3100,40.0000],[116.3100,40.0100],[116.3000,40.0100],[116.3000,40.0000]]]}' AS JSON));

INSERT INTO project_work_area (project_id, work_area_id)
VALUES (9001, 9001);

COMMIT;
