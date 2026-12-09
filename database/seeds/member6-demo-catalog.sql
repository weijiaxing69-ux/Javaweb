-- 可重复执行：为成员6本地演示库补充多项目、多作业区、分区和执行人员。
-- 以下账号是本地流程演示占位用户，不设置或展示登录密码。
START TRANSACTION;

INSERT INTO sys_user (username, password_hash, display_name, status)
VALUES
  ('member6-sample-worker-01', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '林晓雨', 'ACTIVE'),
  ('member6-sample-worker-02', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '陈嘉禾', 'ACTIVE'),
  ('member6-sample-worker-03', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '赵闻溪', 'ACTIVE'),
  ('member6-sample-worker-04', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '周见山', 'ACTIVE')
ON DUPLICATE KEY UPDATE display_name=VALUES(display_name), status='ACTIVE';

INSERT INTO org_member (organization_id, user_id, duty, status, joined_at)
SELECT 9001, u.id, 'WORKER', 'ACTIVE', NOW(3)
FROM sys_user u
WHERE u.username IN ('member6-sample-worker-01', 'member6-sample-worker-02', 'member6-sample-worker-03')
ON DUPLICATE KEY UPDATE duty='WORKER', status='ACTIVE';

INSERT INTO project (organization_id, manager_id, name, description, status)
SELECT 9001, 9001, '北岭森林样线调查', '本地演示样例：北岭林缘与溪谷走查。', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM project WHERE manager_id=9001 AND name='北岭森林样线调查');

INSERT INTO project (organization_id, manager_id, name, description, status)
SELECT 9001, 9001, '滨河湿地鸟类监测', '本地演示样例：滨河湿地栖息地巡查。', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM project WHERE manager_id=9001 AND name='滨河湿地鸟类监测');

INSERT INTO work_area (organization_id, manager_id, name, habitat, admin_region,
                       center_longitude, center_latitude, status, boundary_version, boundary)
SELECT 9001, 9001, '北岭林缘作业区', '落叶林、林缘与灌丛', '北京市海淀区',
       116.3200000, 40.0200000, 'ACTIVE', 1,
       CAST('{"type":"Polygon","coordinates":[[[116.3150,40.0150],[116.3250,40.0150],[116.3250,40.0250],[116.3150,40.0250],[116.3150,40.0150]]]}' AS JSON)
WHERE NOT EXISTS (SELECT 1 FROM work_area WHERE manager_id=9001 AND name='北岭林缘作业区');

INSERT INTO work_area (organization_id, manager_id, name, habitat, admin_region,
                       center_longitude, center_latitude, status, boundary_version, boundary)
SELECT 9001, 9001, '溪谷样线作业区', '溪流、河岸林与草本带', '北京市海淀区',
       116.3320000, 40.0200000, 'ACTIVE', 1,
       CAST('{"type":"Polygon","coordinates":[[[116.3270,40.0150],[116.3370,40.0150],[116.3370,40.0250],[116.3270,40.0250],[116.3270,40.0150]]]}' AS JSON)
WHERE NOT EXISTS (SELECT 1 FROM work_area WHERE manager_id=9001 AND name='溪谷样线作业区');

INSERT INTO work_area (organization_id, manager_id, name, habitat, admin_region,
                       center_longitude, center_latitude, status, boundary_version, boundary)
SELECT 9001, 9001, '滨河湿地巡查作业区', '芦苇、浅滩与开阔水面', '北京市海淀区',
       116.2900000, 40.0250000, 'ACTIVE', 1,
       CAST('{"type":"Polygon","coordinates":[[[116.2850,40.0200],[116.2950,40.0200],[116.2950,40.0300],[116.2850,40.0300],[116.2850,40.0200]]]}' AS JSON)
WHERE NOT EXISTS (SELECT 1 FROM work_area WHERE manager_id=9001 AND name='滨河湿地巡查作业区');

SET @forest_project = (SELECT id FROM project WHERE manager_id=9001 AND name='北岭森林样线调查' ORDER BY id DESC LIMIT 1);
SET @wetland_project = (SELECT id FROM project WHERE manager_id=9001 AND name='滨河湿地鸟类监测' ORDER BY id DESC LIMIT 1);
SET @forest_area = (SELECT id FROM work_area WHERE manager_id=9001 AND name='北岭林缘作业区' ORDER BY id DESC LIMIT 1);
SET @creek_area = (SELECT id FROM work_area WHERE manager_id=9001 AND name='溪谷样线作业区' ORDER BY id DESC LIMIT 1);
SET @wetland_area = (SELECT id FROM work_area WHERE manager_id=9001 AND name='滨河湿地巡查作业区' ORDER BY id DESC LIMIT 1);
SET @base_project = (SELECT id FROM project WHERE manager_id=9001 AND name='无人机巡查演示项目' ORDER BY id DESC LIMIT 1);
SET @base_area = (SELECT id FROM work_area WHERE manager_id=9001 AND name='林缘演示作业区' ORDER BY id DESC LIMIT 1);

INSERT INTO work_area (organization_id, manager_id, name, habitat, admin_region,
                       center_longitude, center_latitude, status, boundary_version, boundary)
SELECT 9001, 9001, '林缘东侧作业区', '林缘、次生灌丛与草本带', '北京市海淀区',
       116.3170000, 40.0050000, 'ACTIVE', 1,
       CAST('{"type":"Polygon","coordinates":[[[116.3120,40.0000],[116.3220,40.0000],[116.3220,40.0100],[116.3120,40.0100],[116.3120,40.0000]]]}' AS JSON)
WHERE NOT EXISTS (SELECT 1 FROM work_area WHERE manager_id=9001 AND name='林缘东侧作业区');
SET @base_area_east = (SELECT id FROM work_area WHERE manager_id=9001 AND name='林缘东侧作业区' ORDER BY id DESC LIMIT 1);

INSERT INTO project_work_area (project_id, work_area_id)
SELECT @base_project, @base_area_east WHERE NOT EXISTS
  (SELECT 1 FROM project_work_area WHERE project_id=@base_project AND work_area_id=@base_area_east);

INSERT INTO project_work_area (project_id, work_area_id)
SELECT @forest_project, @forest_area WHERE NOT EXISTS
  (SELECT 1 FROM project_work_area WHERE project_id=@forest_project AND work_area_id=@forest_area);
INSERT INTO project_work_area (project_id, work_area_id)
SELECT @forest_project, @creek_area WHERE NOT EXISTS
  (SELECT 1 FROM project_work_area WHERE project_id=@forest_project AND work_area_id=@creek_area);
INSERT INTO project_work_area (project_id, work_area_id)
SELECT @wetland_project, @wetland_area WHERE NOT EXISTS
  (SELECT 1 FROM project_work_area WHERE project_id=@wetland_project AND work_area_id=@wetland_area);

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @forest_area, 9001, 'NR-01', '北坡林缘分区',
       CAST('{"type":"Polygon","coordinates":[[[116.3160,40.0210],[116.3200,40.0210],[116.3200,40.0240],[116.3160,40.0240],[116.3160,40.0210]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@forest_area AND code='NR-01');

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @forest_area, 9001, 'NR-02', '次生灌丛分区',
       CAST('{"type":"Polygon","coordinates":[[[116.3205,40.0160],[116.3240,40.0160],[116.3240,40.0200],[116.3205,40.0200],[116.3205,40.0160]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@forest_area AND code='NR-02');

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @creek_area, 9001, 'CK-01', '溪谷西段分区',
       CAST('{"type":"Polygon","coordinates":[[[116.3280,40.0180],[116.3320,40.0180],[116.3320,40.0220],[116.3280,40.0220],[116.3280,40.0180]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@creek_area AND code='CK-01');

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @wetland_area, 9001, 'WH-01', '北岸芦苇滩分区',
       CAST('{"type":"Polygon","coordinates":[[[116.2860,40.0250],[116.2900,40.0250],[116.2900,40.0290],[116.2860,40.0290],[116.2860,40.0250]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@wetland_area AND code='WH-01');

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @wetland_area, 9001, 'WH-02', '南侧浅水区',
       CAST('{"type":"Polygon","coordinates":[[[116.2905,40.0210],[116.2940,40.0210],[116.2940,40.0245],[116.2905,40.0245],[116.2905,40.0210]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@wetland_area AND code='WH-02');

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @base_area, 9001, 'LS-01', '林缘西侧分区',
       CAST('{"type":"Polygon","coordinates":[[[116.3010,40.0010],[116.3040,40.0010],[116.3040,40.0040],[116.3010,40.0040],[116.3010,40.0010]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@base_area AND code='LS-01');

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @base_area, 9001, 'LS-02', '林缘东侧分区',
       CAST('{"type":"Polygon","coordinates":[[[116.3060,40.0060],[116.3090,40.0060],[116.3090,40.0090],[116.3060,40.0090],[116.3060,40.0060]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@base_area AND code='LS-02');

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @base_area_east, 9001, 'LE-01', '东侧林缘分区',
       CAST('{"type":"Polygon","coordinates":[[[116.3130,40.0010],[116.3160,40.0010],[116.3160,40.0040],[116.3130,40.0040],[116.3130,40.0010]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@base_area_east AND code='LE-01');

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @base_area_east, 9001, 'LE-02', '东侧灌丛分区',
       CAST('{"type":"Polygon","coordinates":[[[116.3180,40.0060],[116.3210,40.0060],[116.3210,40.0090],[116.3180,40.0090],[116.3180,40.0060]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@base_area_east AND code='LE-02');

-- 第二个测试单位用于单位间数据隔离验收。
INSERT INTO sys_user (username, password_hash, display_name, status)
VALUES
  ('member6-sample-admin', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '系统管理员演示用户', 'ACTIVE'),
  ('member6-sample-manager-b', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '测试单位B负责人', 'ACTIVE'),
  ('member6-sample-worker-b', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '测试单位B执行人员', 'ACTIVE'),
  ('member6-sample-manager-c', 'LOCAL_DEMO_PLACEHOLDER_NOT_A_PASSWORD', '待授权单位负责人', 'ACTIVE')
ON DUPLICATE KEY UPDATE display_name=VALUES(display_name), status='ACTIVE';

UPDATE organization SET name='自然观察研究中心', description='成员6本地流程演示单位。'
WHERE id=9001 AND deleted_at IS NULL;

SET @admin_user = (SELECT id FROM sys_user WHERE username='member6-sample-admin' LIMIT 1);
SET @manager_b = (SELECT id FROM sys_user WHERE username='member6-sample-manager-b' LIMIT 1);
SET @worker_b = (SELECT id FROM sys_user WHERE username='member6-sample-worker-b' LIMIT 1);
SET @manager_c = (SELECT id FROM sys_user WHERE username='member6-sample-manager-c' LIMIT 1);

INSERT INTO organization (name, description, status, created_by)
SELECT '测试调查单位B', '用于验证单位间项目、区域和任务数据隔离。', 'ACTIVE', 9001
WHERE NOT EXISTS (SELECT 1 FROM organization WHERE name='测试调查单位B');
SET @organization_b = (SELECT id FROM organization WHERE name='测试调查单位B' ORDER BY id DESC LIMIT 1);

INSERT INTO org_member (organization_id, user_id, duty, status, joined_at)
VALUES (@organization_b, @manager_b, 'MANAGER', 'ACTIVE', NOW(3)),
       (@organization_b, @worker_b, 'WORKER', 'ACTIVE', NOW(3))
ON DUPLICATE KEY UPDATE status='ACTIVE';

INSERT INTO project (organization_id, manager_id, name, description, status)
SELECT @organization_b, @manager_b, '单位B林地监测项目', '用于单位间权限隔离验收。', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM project WHERE manager_id=@manager_b AND name='单位B林地监测项目');
SET @project_b = (SELECT id FROM project WHERE manager_id=@manager_b AND name='单位B林地监测项目' ORDER BY id DESC LIMIT 1);

INSERT INTO work_area (organization_id, manager_id, name, habitat, admin_region,
                       center_longitude, center_latitude, status, boundary_version, boundary)
SELECT @organization_b, @manager_b, '单位B样区', '混合林与河岸带', '北京市昌平区',
       116.3500000, 40.0800000, 'ACTIVE', 1,
       CAST('{"type":"Polygon","coordinates":[[[116.3450,40.0750],[116.3550,40.0750],[116.3550,40.0850],[116.3450,40.0850],[116.3450,40.0750]]]}' AS JSON)
WHERE NOT EXISTS (SELECT 1 FROM work_area WHERE manager_id=@manager_b AND name='单位B样区');
SET @area_b = (SELECT id FROM work_area WHERE manager_id=@manager_b AND name='单位B样区' ORDER BY id DESC LIMIT 1);

INSERT INTO project_work_area (project_id, work_area_id)
SELECT @project_b, @area_b WHERE NOT EXISTS
  (SELECT 1 FROM project_work_area WHERE project_id=@project_b AND work_area_id=@area_b);

INSERT INTO subarea (work_area_id, manager_id, code, name, boundary, status)
SELECT @area_b, @manager_b, 'B-01', '单位B西侧样区',
       CAST('{"type":"Polygon","coordinates":[[[116.3460,40.0760],[116.3500,40.0760],[116.3500,40.0800],[116.3460,40.0800],[116.3460,40.0760]]]}' AS JSON), 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM subarea WHERE work_area_id=@area_b AND code='B-01');

INSERT INTO sys_user_role (user_id, role_id, granted_by, granted_at)
SELECT u.id, r.id, 9001, NOW(3)
FROM sys_user u CROSS JOIN sys_role r
WHERE (u.username='member6-sample-admin' AND r.role_code='SYSTEM_ADMIN')
   OR (u.username='member6-sample-manager-b' AND r.role_code='ORG_MANAGER')
   OR (u.username='member6-sample-manager-c' AND r.role_code='ORG_MANAGER')
   OR (u.username='member6-sample-worker-b' AND r.role_code='FIELD_WORKER')
ON DUPLICATE KEY UPDATE granted_by=VALUES(granted_by), granted_at=VALUES(granted_at);

-- 项目参与成员：保留单位成员关系之外的项目内授权范围。
INSERT INTO project_member (project_id, user_id, status, joined_at)
SELECT p.id, u.id, 'ACTIVE', NOW(3)
FROM project p
JOIN org_member om ON om.organization_id=p.organization_id AND om.duty='WORKER' AND om.status='ACTIVE'
JOIN sys_user u ON u.id=om.user_id
WHERE p.organization_id=9001 AND p.deleted_at IS NULL
  AND u.username IN ('member6-field-worker','member6-sample-worker-01','member6-sample-worker-02','member6-sample-worker-03')
ON DUPLICATE KEY UPDATE status='ACTIVE';

INSERT INTO project_member (project_id, user_id, status, joined_at)
SELECT p.id, @worker_b, 'ACTIVE', NOW(3)
FROM project p WHERE p.id=@project_b AND @worker_b IS NOT NULL
ON DUPLICATE KEY UPDATE status='ACTIVE';

INSERT INTO sys_user_role (user_id, role_id, granted_by, granted_at)
SELECT u.id, r.id, 9001, NOW(3)
FROM sys_user u CROSS JOIN sys_role r
WHERE (u.username='member6-demo' AND r.role_code='ORG_MANAGER')
   OR (u.username IN ('member6-field-worker','member6-sample-worker-01','member6-sample-worker-02','member6-sample-worker-03','member6-sample-worker-04')
       AND r.role_code='FIELD_WORKER')
ON DUPLICATE KEY UPDATE granted_by=VALUES(granted_by), granted_at=VALUES(granted_at);

INSERT INTO work_area_boundary_version
  (work_area_id,version_no,center_longitude,center_latitude,measured_at,accuracy_m,source_reason,source,coordinate_system,
   shape_type,radius_m,boundary,created_by)
SELECT wa.id,wa.boundary_version,wa.center_longitude,wa.center_latitude,wa.center_measured_at,wa.center_accuracy_m,wa.center_source_reason,wa.center_source,'WGS84',
       wa.boundary_shape,wa.boundary_radius_m,wa.boundary,wa.manager_id
FROM work_area wa
WHERE wa.deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM work_area_boundary_version v
                  WHERE v.work_area_id=wa.id AND v.version_no=wa.boundary_version);

-- 计划模块只维护 task_plan；这里留一个父任务，让演示任务 ID 9001 能通过外键保存草稿。
INSERT INTO field_task
  (id,project_id,work_area_id,leader_id,task_no,name,method,priority,starts_at,ends_at,objective,status)
SELECT 9001,9001,9001,9001,'MEMBER6-GROUND-9001','地面计划编制演示任务','GROUND','NORMAL',
       NOW(3),DATE_ADD(NOW(3),INTERVAL 30 DAY),'用于演示计划草稿保存、计划点绘制和版本发布。','DRAFT'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM field_task WHERE id=9001);

COMMIT;
