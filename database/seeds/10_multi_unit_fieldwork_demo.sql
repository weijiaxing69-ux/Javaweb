-- 多单位外业测试数据：4个单位、10个作业区、每区3个分区、8个项目、至少2个任务/项目。
-- 依赖 schema/01~03、迁移 20261210/20261212 和 seeds/08、06、07、09。
-- 只适用于重建后的演示库，脚本只插入数据，不创建临时表。

SET NAMES utf8mb4;
START TRANSACTION;

-- 单位 C、D 的管理者和执行人员，密码与其他演示账号相同（123456）。
INSERT INTO sys_user(id, username, password_hash, display_name, email, status, auth_version) VALUES
 (10, 'fw_manager_c', '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '山地生态中心管理员', NULL, 'ACTIVE', 0),
 (11, 'fw_worker_c',  '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '山地生态中心执行员', NULL, 'ACTIVE', 0),
 (12, 'fw_manager_d', '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '城郊调查队管理员', NULL, 'ACTIVE', 0),
 (13, 'fw_worker_d',  '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '城郊调查队执行员', NULL, 'ACTIVE', 0);

INSERT INTO sys_user_role(user_id, role_id, granted_by, granted_at)
SELECT x.user_id, r.id, 1, NOW(3)
FROM (
  SELECT 10 AS user_id, 'ORG_MANAGER' AS role_code
  UNION ALL SELECT 11, 'FIELD_WORKER'
  UNION ALL SELECT 12, 'ORG_MANAGER'
  UNION ALL SELECT 13, 'FIELD_WORKER'
) x
JOIN sys_role r ON r.role_code = x.role_code;

INSERT INTO organization(id, name, description, status, created_by) VALUES
 (3, '山地生态监测中心', '山区林地与溪谷生境的野外调查单位。', 'ACTIVE', 1),
 (4, '城郊生物多样性调查队', '负责城郊绿地、河岸与社区自然观察。', 'ACTIVE', 1);

INSERT INTO org_member(organization_id, user_id, duty, status, joined_at) VALUES
 (3, 10, 'MANAGER', 'ACTIVE', NOW(3)),
 (3, 11, 'WORKER',  'ACTIVE', NOW(3)),
 (4, 12, 'MANAGER', 'ACTIVE', NOW(3)),
 (4, 13, 'WORKER',  'ACTIVE', NOW(3));

-- 单位 B 增加第三个作业区；单位 C、D 各有两个作业区。
INSERT INTO work_area(id, organization_id, manager_id, name, habitat, admin_region,
                      center_longitude, center_latitude, status, boundary_version, boundary) VALUES
 (13, 2, 4,  '湿地南岸芦苇区', '芦苇沼泽与浅水滩地', '北京市延庆区', 116.3950000, 40.0350000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.390,40.030],[116.400,40.030],[116.400,40.040],[116.390,40.040],[116.390,40.030]]]}'),
 (21, 3, 10, '松林沟谷样区', '落叶松林与溪谷灌丛', '北京市昌平区', 116.2050000, 40.1450000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.200,40.140],[116.210,40.140],[116.210,40.150],[116.200,40.150],[116.200,40.140]]]}'),
 (22, 3, 10, '山脊混交林样区', '针阔混交林与林缘草地', '北京市昌平区', 116.2250000, 40.1550000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.220,40.150],[116.230,40.150],[116.230,40.160],[116.220,40.160],[116.220,40.150]]]}'),
 (31, 4, 12, '河岸公园调查区', '河岸林、草地与缓流水域', '北京市通州区', 116.4350000, 39.9850000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.430,39.980],[116.440,39.980],[116.440,39.990],[116.430,39.990],[116.430,39.980]]]}'),
 (32, 4, 12, '城郊林地调查区', '次生林与农田防护林', '北京市通州区', 116.4550000, 39.9950000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.450,39.990],[116.460,39.990],[116.460,40.000],[116.450,40.000],[116.450,39.990]]] }');

INSERT INTO project(id, organization_id, manager_id, name, description, status) VALUES
 (21, 3, 10, '昌平山地春季生态调查', '调查沟谷与山脊林地中的鸟类、植物和生境变化。', 'ACTIVE'),
 (22, 3, 10, '山地林缘无人机巡查', '以地面样点和无人机影像共同记录林缘状况。', 'ACTIVE'),
 (31, 4, 12, '通州河岸生境调查', '记录河岸公园水陆交错带的物种与生境。', 'ACTIVE'),
 (32, 4, 12, '城郊林地季节巡查', '持续观察城郊林地及农田防护林的季节变化。', 'ACTIVE');

INSERT INTO project_work_area(project_id, work_area_id) VALUES
 (12, 13),
 (21, 21), (21, 22),
 (22, 21), (22, 22),
 (31, 31), (31, 32),
 (32, 31), (32, 32);

-- 每个作业区划成三个小分区。各分区边界都在对应作业区内，坐标为 WGS84。
INSERT INTO subarea(work_area_id, manager_id, code, name, boundary, boundary_version, status)
SELECT d.work_area_id, d.manager_id, d.code, d.name,
       JSON_OBJECT('type', 'Polygon', 'coordinates',
         JSON_ARRAY(JSON_ARRAY(
           JSON_ARRAY(ROUND(d.center_lon - 0.0008, 7), ROUND(d.center_lat - 0.0008, 7)),
           JSON_ARRAY(ROUND(d.center_lon + 0.0008, 7), ROUND(d.center_lat - 0.0008, 7)),
           JSON_ARRAY(ROUND(d.center_lon + 0.0008, 7), ROUND(d.center_lat + 0.0008, 7)),
           JSON_ARRAY(ROUND(d.center_lon - 0.0008, 7), ROUND(d.center_lat + 0.0008, 7)),
           JSON_ARRAY(ROUND(d.center_lon - 0.0008, 7), ROUND(d.center_lat - 0.0008, 7))
         ))),
       1, 'ACTIVE'
FROM (
  SELECT 1 AS work_area_id, 2 AS manager_id, 'Z01' AS code, '西侧样区' AS name, 116.3020 AS center_lon, 40.0050 AS center_lat
  UNION ALL SELECT 1, 2, 'Z02', '中心样区', 116.3050, 40.0050
  UNION ALL SELECT 1, 2, 'Z03', '东侧样区', 116.3080, 40.0050
  UNION ALL SELECT 2, 2, 'Z01', '北侧林缘', 116.3220, 40.0150
  UNION ALL SELECT 2, 2, 'Z02', '中心林地', 116.3250, 40.0150
  UNION ALL SELECT 2, 2, 'Z03', '南侧林缘', 116.3280, 40.0150
  UNION ALL SELECT 3, 4, 'Z01', '北岸浅滩', 116.3520, 40.0250
  UNION ALL SELECT 3, 4, 'Z02', '湿地中心', 116.3550, 40.0250
  UNION ALL SELECT 3, 4, 'Z03', '南岸芦苇带', 116.3580, 40.0250
  UNION ALL SELECT 11, 2, 'Z01', '西侧林地', 116.3420, 40.0450
  UNION ALL SELECT 11, 2, 'Z02', '中心林地', 116.3450, 40.0450
  UNION ALL SELECT 11, 2, 'Z03', '东侧林缘', 116.3480, 40.0450
  UNION ALL SELECT 12, 4, 'Z01', '西岸湿地', 116.3720, 40.0450
  UNION ALL SELECT 12, 4, 'Z02', '湿地中心', 116.3750, 40.0450
  UNION ALL SELECT 12, 4, 'Z03', '东岸浅滩', 116.3780, 40.0450
  UNION ALL SELECT 13, 4, 'Z01', '北侧芦苇区', 116.3920, 40.0350
  UNION ALL SELECT 13, 4, 'Z02', '中心浅水区', 116.3950, 40.0350
  UNION ALL SELECT 13, 4, 'Z03', '南侧滩地区', 116.3980, 40.0350
  UNION ALL SELECT 21, 10, 'Z01', '西侧沟谷', 116.2020, 40.1450
  UNION ALL SELECT 21, 10, 'Z02', '溪谷中心', 116.2050, 40.1450
  UNION ALL SELECT 21, 10, 'Z03', '东侧林坡', 116.2080, 40.1450
  UNION ALL SELECT 22, 10, 'Z01', '西侧山脊', 116.2220, 40.1550
  UNION ALL SELECT 22, 10, 'Z02', '混交林中心', 116.2250, 40.1550
  UNION ALL SELECT 22, 10, 'Z03', '东侧草坡', 116.2280, 40.1550
  UNION ALL SELECT 31, 12, 'Z01', '上游河岸', 116.4320, 39.9850
  UNION ALL SELECT 31, 12, 'Z02', '公园中心段', 116.4350, 39.9850
  UNION ALL SELECT 31, 12, 'Z03', '下游河岸', 116.4380, 39.9850
  UNION ALL SELECT 32, 12, 'Z01', '西侧防护林', 116.4520, 39.9950
  UNION ALL SELECT 32, 12, 'Z02', '林地中心', 116.4550, 39.9950
  UNION ALL SELECT 32, 12, 'Z03', '东侧林缘', 116.4580, 39.9950
) d;

-- 给项目补齐可操作的任务。每个任务都有负责人、单位内执行人、分区和发布计划。
INSERT INTO field_task(id, project_id, work_area_id, subarea_id, leader_id, target_species_id,
                       task_no, name, method, priority, starts_at, ends_at, objective, status, current_plan_id)
SELECT d.task_id, d.project_id, d.work_area_id, s.id, d.leader_id, NULL,
       d.task_no, d.name, d.method, d.priority,
       DATE_SUB(NOW(3), INTERVAL 1 HOUR), DATE_ADD(NOW(3), INTERVAL 30 DAY),
       d.objective, 'PENDING_START', NULL
FROM (
  SELECT 9110 AS task_id, 1 AS project_id, 1 AS work_area_id, 2 AS leader_id, 'fw_worker_a' AS worker_name, 'Z02' AS sub_code, 'A-G-001' AS task_no, '林地中心固定样点调查' AS name, 'GROUND' AS method, 'NORMAL' AS priority, '记录中心样区的鸟类活动、植物物候和生境。' AS objective
  UNION ALL SELECT 9111, 1, 2, 2, 'fw_worker_a', 'Z02', 'A-D-001', '山地林缘无人机巡查', 'DRONE', 'HIGH', '采集林缘样线影像并记录地表变化。'
  UNION ALL SELECT 9112, 12, 13, 4, 'fw_worker_b', 'Z02', 'B-G-001', '湿地南岸浅水样点调查', 'GROUND', 'NORMAL', '记录浅水区鸟类、植被覆盖和现场水况。'
  UNION ALL SELECT 9113, 21, 21, 10, 'fw_worker_c', 'Z02', 'C-G-001', '松林沟谷植物样点调查', 'GROUND', 'HIGH', '调查沟谷林下植物和鸟类活动情况。'
  UNION ALL SELECT 9114, 21, 22, 10, 'fw_worker_c', 'Z02', 'C-D-001', '山脊混交林航线巡查', 'DRONE', 'NORMAL', '沿规划样线采集混交林冠层影像。'
  UNION ALL SELECT 9115, 22, 21, 10, 'fw_worker_c', 'Z02', 'C-G-002', '溪谷鸟类晨间复核', 'GROUND', 'NORMAL', '记录晨间鸟类种类、数量和活动行为。'
  UNION ALL SELECT 9116, 22, 22, 10, 'fw_worker_c', 'Z02', 'C-D-002', '山脊林缘影像复查', 'DRONE', 'HIGH', '补充采集林缘与草坡交界处的影像。'
  UNION ALL SELECT 9117, 31, 31, 12, 'fw_worker_d', 'Z02', 'D-G-001', '上游河岸生境观察', 'GROUND', 'NORMAL', '记录河岸植被、水鸟及人类活动痕迹。'
  UNION ALL SELECT 9118, 31, 32, 12, 'fw_worker_d', 'Z02', 'D-D-001', '城郊林地无人机巡查', 'DRONE', 'NORMAL', '获取林地斑块和防护林连接带影像。'
  UNION ALL SELECT 9119, 32, 31, 12, 'fw_worker_d', 'Z02', 'D-G-002', '河岸公园植物复查', 'GROUND', 'LOW', '复查河岸常见植物及开花结果情况。'
  UNION ALL SELECT 9120, 32, 32, 12, 'fw_worker_d', 'Z02', 'D-D-002', '农田防护林航线调查', 'DRONE', 'NORMAL', '沿防护林样线记录林带连续性与冠层情况。'
) d
JOIN subarea s ON s.work_area_id = d.work_area_id AND s.code = d.sub_code;

INSERT INTO task_assignee(task_id, user_id, accept_status, responded_at, reason)
SELECT t.id, u.id, 'ACCEPTED', NOW(3), NULL
FROM field_task t
JOIN (
  SELECT 9110 AS task_id, 'fw_worker_a' AS username
  UNION ALL SELECT 9111, 'fw_worker_a'
  UNION ALL SELECT 9112, 'fw_worker_b'
  UNION ALL SELECT 9113, 'fw_worker_c'
  UNION ALL SELECT 9114, 'fw_worker_c'
  UNION ALL SELECT 9115, 'fw_worker_c'
  UNION ALL SELECT 9116, 'fw_worker_c'
  UNION ALL SELECT 9117, 'fw_worker_d'
  UNION ALL SELECT 9118, 'fw_worker_d'
  UNION ALL SELECT 9119, 'fw_worker_d'
  UNION ALL SELECT 9120, 'fw_worker_d'
) a ON a.task_id = t.id
JOIN sys_user u ON u.username = a.username;

INSERT INTO task_plan(id, task_id, status, lock_version, version_no, area_snapshot,
                      requirements, task_snapshot, published_by, published_at)
SELECT t.id + 100, t.id, 'PUBLISHED', 1, 1,
       JSON_OBJECT(
         'boundaryVersion', s.boundary_version,
         'scopeBoundaryVersion', s.boundary_version,
         'workAreaBoundaryVersion', w.boundary_version,
         'subareaId', s.id,
         'subareaBoundaryVersion', s.boundary_version,
         'subareaBoundary', s.boundary,
         'boundary', s.boundary,
         'scopeBoundary', s.boundary,
         'taskBoundary', s.boundary,
         'workAreaBoundary', w.boundary
       ),
       CASE WHEN t.method = 'DRONE' THEN
         JSON_OBJECT('drone', JSON_OBJECT(
           'enabled', TRUE,
           'imageRequirements', JSON_OBJECT('resolution', '20 MP', 'overlap', '70%', 'captureMode', '网格巡查'),
           'surveyArea', s.boundary,
           'takeoffPoint', JSON_OBJECT('type', 'Point', 'coordinates', JSON_ARRAY(w.center_longitude, w.center_latitude - 0.0003)),
           'landingPoint', JSON_OBJECT('type', 'Point', 'coordinates', JSON_ARRAY(w.center_longitude, w.center_latitude + 0.0003))
         ))
       ELSE JSON_OBJECT('minPhotos', 1, 'minAudio', 0) END,
       JSON_OBJECT('taskId', t.id, 'taskNo', t.task_no, 'name', t.name,
                   'executionMethod', t.method, 'startsAt', t.starts_at, 'endsAt', t.ends_at,
                   'leaderId', t.leader_id),
       t.leader_id, NOW(3)
FROM field_task t
JOIN work_area w ON w.id = t.work_area_id
JOIN subarea s ON s.id = t.subarea_id
WHERE t.id BETWEEN 9110 AND 9120;

UPDATE field_task SET current_plan_id = id + 100 WHERE id BETWEEN 9110 AND 9120;

INSERT INTO plan_site(id, plan_id, code, name, site_type, order_no, geometry, must_visit,
                      arrival_radius_m, max_accuracy_m, min_photos, min_audio, instructions)
SELECT t.id + 200, t.id + 100,
       CASE WHEN t.method = 'GROUND' THEN 'P01' ELSE 'L01' END,
       CASE WHEN t.method = 'GROUND' THEN CONCAT(w.name, '中心调查点') ELSE CONCAT(w.name, '巡查样线') END,
       CASE WHEN t.method = 'GROUND' THEN 'POINT' ELSE 'LINE' END,
       1,
       CASE WHEN t.method = 'GROUND' THEN
         JSON_OBJECT('type', 'Point', 'coordinates', JSON_ARRAY(w.center_longitude, w.center_latitude))
       ELSE
         JSON_OBJECT('type', 'LineString', 'coordinates', JSON_ARRAY(
           JSON_ARRAY(w.center_longitude - 0.0004, w.center_latitude - 0.0003),
           JSON_ARRAY(w.center_longitude, w.center_latitude),
           JSON_ARRAY(w.center_longitude + 0.0004, w.center_latitude + 0.0003)
         ))
       END,
       CASE WHEN t.method = 'GROUND' THEN 1 ELSE 0 END,
       CASE WHEN t.method = 'GROUND' THEN 60 ELSE NULL END,
       CASE WHEN t.method = 'GROUND' THEN 30 ELSE NULL END,
       CASE WHEN t.method = 'GROUND' THEN 1 ELSE 0 END,
       0,
       CASE WHEN t.method = 'GROUND' THEN '到达样点后完成现场记录。' ELSE '按计划样线飞行并记录现场情况。' END
FROM field_task t
JOIN work_area w ON w.id = t.work_area_id
WHERE t.id BETWEEN 9110 AND 9120;

COMMIT;

-- 新增账号密码统一为 123456：fw_manager_c/fw_worker_c、fw_manager_d/fw_worker_d。
