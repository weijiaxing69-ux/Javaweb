-- 课程设计演示账号与基础组织数据。
-- 仅在空库上执行一次（schema/01~03 之后、seeds/07 之前）。
-- 所有演示账号密码统一为 123456（BCrypt 哈希在下方给出）。
-- 账号 id 固定为 1~9，是为了让 seeds/07_demo_volume.sql 的演示数据能直接引用。

SET NAMES utf8mb4;
START TRANSACTION;

-- 1. 演示账号（id 固定，密码均为 123456）
INSERT INTO sys_user(id, username, password_hash, display_name, email, status, auth_version) VALUES
 (1, 'fw_admin',     '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '课设演示管理员',   NULL, 'ACTIVE', 0),
 (2, 'fw_manager_a', '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '林地甲单位管理者', NULL, 'ACTIVE', 0),
 (3, 'fw_worker_a',  '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '林地甲作业人员',   NULL, 'ACTIVE', 0),
 (4, 'fw_manager_b', '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '湿地乙单位管理者', NULL, 'ACTIVE', 0),
 (5, 'fw_worker_b',  '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '湿地乙作业人员',   NULL, 'ACTIVE', 0),
 (6, 'fw_user',      '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '普通注册用户',     NULL, 'ACTIVE', 0),
 (7, 'fw_user2',     '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '普通用户2',        NULL, 'ACTIVE', 0),
 (8, 'expert_demo',  '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '演示专家',         NULL, 'ACTIVE', 0),
 (9, 'fw_worker_a2', '$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC', '林业工作人员2',    NULL, 'ACTIVE', 0);

-- 2. 角色授权
INSERT INTO sys_user_role(user_id, role_id, granted_by, granted_at)
SELECT 1, r.id, 1, NOW(3) FROM sys_role r WHERE r.role_code = 'SUPER_ADMIN';
INSERT INTO sys_user_role(user_id, role_id, granted_by, granted_at)
SELECT u.user_id, r.id, 1, NOW(3)
FROM (SELECT 2 AS user_id, 'ORG_MANAGER' AS role_code
      UNION ALL SELECT 3, 'FIELD_WORKER'
      UNION ALL SELECT 4, 'ORG_MANAGER'
      UNION ALL SELECT 5, 'FIELD_WORKER'
      UNION ALL SELECT 6, 'REGISTERED_USER'
      UNION ALL SELECT 7, 'REGISTERED_USER'
      UNION ALL SELECT 8, 'REGISTERED_USER'
      UNION ALL SELECT 8, 'EXPERT'
      UNION ALL SELECT 9, 'REGISTERED_USER'
      UNION ALL SELECT 9, 'FIELD_WORKER') u
JOIN sys_role r ON r.role_code = u.role_code;

-- 3. 演示单位与成员关系
INSERT INTO organization(id, name, description, status, created_by) VALUES
 (1, '演示林地调查单位A', '课程设计演示单位：林地调查', 'ACTIVE', 1),
 (2, '演示湿地调查单位B', '课程设计演示单位：湿地调查', 'ACTIVE', 1);

INSERT INTO org_member(organization_id, user_id, duty, status, joined_at) VALUES
 (1, 2, 'MANAGER', 'ACTIVE', NOW(3)),
 (1, 3, 'WORKER',  'ACTIVE', NOW(3)),
 (1, 9, 'WORKER',  'ACTIVE', NOW(3)),
 (2, 4, 'MANAGER', 'ACTIVE', NOW(3)),
 (2, 5, 'WORKER',  'ACTIVE', NOW(3));

-- 4. 演示专家资格（fw_worker_a2 之外的 expert_demo）
INSERT INTO expert_application(id, user_id, application_no, direction, biography,
                              status, reviewed_by, reviewed_at, review_note)
VALUES (1, 8, 1, '鸟类识别', '课程设计演示专家：鸟类与湿地生态方向。',
        'APPROVED', 1, NOW(3), '演示数据初始化');

INSERT INTO expert_profile(id, user_id, direction, biography, status,
                           last_approved_application_id, approved_at)
VALUES (1, 8, '鸟类识别', '课程设计演示专家：鸟类与湿地生态方向。',
        'ACTIVE', 1, NOW(3));

-- 5. 演示作业区（WGS84 矩形边界）与项目
INSERT INTO work_area(id, organization_id, manager_id, name, habitat, admin_region,
                      center_longitude, center_latitude, status, boundary_version, boundary) VALUES
 (1, 1, 2, '测试作业区1', '阔叶林', '北京市海淀区', 116.3050000, 40.0050000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.30,40.00],[116.31,40.00],[116.31,40.01],[116.30,40.01],[116.30,40.00]]]}'),
 (2, 1, 2, '测试作业区2', '山地针阔混交林', '北京市海淀区', 116.3250000, 40.0150000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.32,40.01],[116.33,40.01],[116.33,40.02],[116.32,40.02],[116.32,40.01]]]}'),
 (3, 2, 4, '测试作业区3', '浅水湿地与滩涂', '北京市延庆区', 116.3550000, 40.0250000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.35,40.02],[116.36,40.02],[116.36,40.03],[116.35,40.03],[116.35,40.02]]]}');

INSERT INTO project(id, organization_id, manager_id, name, description, status) VALUES
 (1, 1, 2, '演示项目1', '课程设计演示：林地调查项目', 'ACTIVE'),
 (2, 2, 4, '演示项目2', '课程设计演示：湿地调查项目', 'ACTIVE');

INSERT INTO project_work_area(project_id, work_area_id) VALUES (1, 1), (1, 2), (2, 3);

COMMIT;

-- 演示账号：
-- fw_admin / fw_manager_a / fw_worker_a / fw_manager_b / fw_worker_b
-- fw_user / fw_user2 / expert_demo / fw_worker_a2，密码均为 123456。
