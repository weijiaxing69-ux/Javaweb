-- 外业执行与无人机演示数据；依赖 schema/01~03、seeds/08_demo_accounts.sql。
-- 执行前先运行 install_demo_media.ps1，把公开测试媒体复制到 backend/runtime/uploads。
-- 仅在空的演示业务库执行一次。任务数据为构造样例，媒体来源与许可见 测试媒体文件/README.txt。
SET NAMES utf8mb4;
START TRANSACTION;

-- 额外的作业区和项目，让项目/作业区/任务列表不只显示一个选项。
INSERT INTO work_area(id, organization_id, manager_id, name, habitat, admin_region,
                      center_longitude, center_latitude, status, boundary_version, boundary) VALUES
 (11, 1, 2, '演示林地C', '针阔混交林', '北京市海淀区', 116.3450000, 40.0450000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.34,40.04],[116.35,40.04],[116.35,40.05],[116.34,40.05],[116.34,40.04]]]}'),
 (12, 2, 4, '演示湿地D', '河岸浅滩与芦苇荡', '北京市延庆区', 116.3750000, 40.0450000, 'ACTIVE', 1,
  '{"type":"Polygon","coordinates":[[[116.37,40.04],[116.38,40.04],[116.38,40.05],[116.37,40.05],[116.37,40.04]]]}');

INSERT INTO project(id, organization_id, manager_id, name, description, status) VALUES
 (11, 1, 2, '春季林地鸟类与植物调查', '新增测试项目：地面样点与无人机影像并行采集。', 'ACTIVE'),
 (12, 2, 4, '延庆湿地巡查补充项目', '新增测试项目：验证第二单位隔离及无人机架次。', 'ACTIVE');
INSERT INTO project_work_area(project_id, work_area_id) VALUES (11, 1), (11, 2), (11, 11), (12, 3), (12, 12);

-- 覆盖地面/无人机两种方式及进行中、待验收、待开始、已完成、草稿状态。
INSERT INTO field_task(id, project_id, work_area_id, subarea_id, leader_id, target_species_id,
                       task_no, name, method, priority, starts_at, ends_at, objective, status, current_plan_id) VALUES
 (9101, 11, 1, NULL, 2, NULL, 'DEMO-GROUND-101', '林地固定样点走查', 'GROUND', 'HIGH', DATE_SUB(NOW(3), INTERVAL 1 DAY), DATE_ADD(NOW(3), INTERVAL 5 DAY), '记录林下鸟类活动、植物物候和现场生境。', 'RUNNING', NULL),
 (9102, 11, 2, NULL, 2, NULL, 'DEMO-DRONE-102', '山地林缘无人机巡查', 'DRONE', 'NORMAL', DATE_SUB(NOW(3), INTERVAL 1 DAY), DATE_ADD(NOW(3), INTERVAL 4 DAY), '巡查林缘生境并采集原始影像。', 'RUNNING', NULL),
 (9103, 2, 3, NULL, 4, NULL, 'DEMO-GROUND-201', '湿地候鸟地面复核', 'GROUND', 'HIGH', DATE_SUB(NOW(3), INTERVAL 2 DAY), DATE_ADD(NOW(3), INTERVAL 2 DAY), '复核湿地鸟类记录并提交现场总结。', 'PENDING_REVIEW', NULL),
 (9104, 2, 3, NULL, 4, NULL, 'DEMO-DRONE-202', '芦苇荡巡查与影像归档', 'DRONE', 'NORMAL', DATE_SUB(NOW(3), INTERVAL 7 DAY), DATE_SUB(NOW(3), INTERVAL 2 DAY), '完成芦苇荡普查和影像记录。', 'COMPLETED', NULL),
 (9105, 11, 11, NULL, 2, NULL, 'DEMO-GROUND-103', '新林地植物样点调查', 'GROUND', 'NORMAL', DATE_ADD(NOW(3), INTERVAL 1 DAY), DATE_ADD(NOW(3), INTERVAL 8 DAY), '按发布计划完成植物样点观察与照片采集。', 'PENDING_START', NULL),
 (9106, 12, 12, NULL, 4, NULL, 'DEMO-DRONE-203', '湿地东区无人机巡查', 'DRONE', 'HIGH', DATE_SUB(NOW(3), INTERVAL 1 DAY), DATE_ADD(NOW(3), INTERVAL 3 DAY), '记录湿地水面、岸线及鸟类活动。', 'RUNNING', NULL),
 (9107, 11, 11, NULL, 2, NULL, 'DEMO-DRAFT-104', '森林样线补充计划', 'GROUND', 'LOW', DATE_ADD(NOW(3), INTERVAL 4 DAY), DATE_ADD(NOW(3), INTERVAL 10 DAY), '待负责人补全走查点后发布。', 'DRAFT', NULL);

INSERT INTO task_assignee(task_id, user_id, accept_status, responded_at, reason) VALUES
 (9101, 3, 'ACCEPTED', NOW(3), NULL), (9101, 9, 'ACCEPTED', NOW(3), NULL),
 (9102, 9, 'ACCEPTED', NOW(3), NULL), (9103, 5, 'ACCEPTED', NOW(3), NULL),
 (9104, 5, 'ACCEPTED', NOW(3), NULL), (9105, 3, 'ACCEPTED', NOW(3), NULL),
 (9106, 5, 'ACCEPTED', NOW(3), NULL), (9107, 3, 'PENDING', NULL, NULL);

-- 6 份当前计划快照；地面计划存 Point，无人机计划存 LineString 和起降/普查几何。
INSERT INTO task_plan(id, task_id, status, lock_version, version_no, area_snapshot, requirements, task_snapshot, published_by, published_at) VALUES
 (9201, 9101, 'PUBLISHED', 1, 1,
  '{"workAreaName":"测试作业区1","workAreaBoundaryVersion":1,"workAreaBoundary":{"type":"Polygon","coordinates":[[[116.30,40.00],[116.31,40.00],[116.31,40.01],[116.30,40.01],[116.30,40.00]]]},"scopeBoundary":{"type":"Polygon","coordinates":[[[116.30,40.00],[116.31,40.00],[116.31,40.01],[116.30,40.01],[116.30,40.00]]]},"taskBoundary":{"type":"Polygon","coordinates":[[[116.301,40.001],[116.309,40.001],[116.309,40.009],[116.301,40.009],[116.301,40.001]]]}}',
  '{"minPhotos":1,"minAudio":0}',
  '{"taskNo":"DEMO-GROUND-101","name":"林地固定样点走查","executionMethod":"GROUND","targetSpecies":"待鉴定"}', 2, NOW(3)),
 (9202, 9102, 'PUBLISHED', 1, 1,
  '{"workAreaName":"测试作业区2","workAreaBoundaryVersion":1,"workAreaBoundary":{"type":"Polygon","coordinates":[[[116.32,40.01],[116.33,40.01],[116.33,40.02],[116.32,40.02],[116.32,40.01]]]},"scopeBoundary":{"type":"Polygon","coordinates":[[[116.32,40.01],[116.33,40.01],[116.33,40.02],[116.32,40.02],[116.32,40.01]]]},"taskBoundary":{"type":"Polygon","coordinates":[[[116.321,40.011],[116.329,40.011],[116.329,40.019],[116.321,40.019],[116.321,40.011]]]}}',
  '{"drone":{"enabled":true,"surveyArea":{"type":"Polygon","coordinates":[[[116.322,40.012],[116.328,40.012],[116.328,40.018],[116.322,40.018],[116.322,40.012]]]},"takeoffPoint":{"type":"Point","coordinates":[116.3215,40.0115]},"landingPoint":{"type":"Point","coordinates":[116.3285,40.0185]},"imageRequirements":{"resolution":"20 MP","overlap":"70%","captureMode":"垂直拍摄"}}}',
  '{"taskNo":"DEMO-DRONE-102","name":"山地林缘无人机巡查","executionMethod":"DRONE"}', 2, NOW(3)),
 (9203, 9103, 'PUBLISHED', 1, 1,
  '{"workAreaName":"测试作业区3","workAreaBoundaryVersion":1,"workAreaBoundary":{"type":"Polygon","coordinates":[[[116.35,40.02],[116.36,40.02],[116.36,40.03],[116.35,40.03],[116.35,40.02]]]},"scopeBoundary":{"type":"Polygon","coordinates":[[[116.35,40.02],[116.36,40.02],[116.36,40.03],[116.35,40.03],[116.35,40.02]]]},"taskBoundary":{"type":"Polygon","coordinates":[[[116.351,40.021],[116.359,40.021],[116.359,40.029],[116.351,40.029],[116.351,40.021]]]}}',
  '{"minPhotos":1,"minAudio":1}',
  '{"taskNo":"DEMO-GROUND-201","name":"湿地候鸟地面复核","executionMethod":"GROUND"}', 4, NOW(3)),
 (9204, 9104, 'PUBLISHED', 1, 1,
  '{"workAreaName":"测试作业区3","workAreaBoundaryVersion":1,"workAreaBoundary":{"type":"Polygon","coordinates":[[[116.35,40.02],[116.36,40.02],[116.36,40.03],[116.35,40.03],[116.35,40.02]]]},"scopeBoundary":{"type":"Polygon","coordinates":[[[116.35,40.02],[116.36,40.02],[116.36,40.03],[116.35,40.03],[116.35,40.02]]]},"taskBoundary":{"type":"Polygon","coordinates":[[[116.351,40.021],[116.359,40.021],[116.359,40.029],[116.351,40.029],[116.351,40.021]]]}}',
  '{"drone":{"enabled":true,"surveyArea":{"type":"Polygon","coordinates":[[[116.352,40.022],[116.358,40.022],[116.358,40.028],[116.352,40.028],[116.352,40.022]]]},"takeoffPoint":{"type":"Point","coordinates":[116.3515,40.0215]},"landingPoint":{"type":"Point","coordinates":[116.3585,40.0285]},"imageRequirements":{"resolution":"24 MP","overlap":"75%","captureMode":"网格巡查"}}}',
  '{"taskNo":"DEMO-DRONE-202","name":"芦苇荡巡查与影像归档","executionMethod":"DRONE"}', 4, NOW(3)),
 (9205, 9105, 'PUBLISHED', 1, 1,
  '{"workAreaName":"演示林地C","workAreaBoundaryVersion":1,"workAreaBoundary":{"type":"Polygon","coordinates":[[[116.34,40.04],[116.35,40.04],[116.35,40.05],[116.34,40.05],[116.34,40.04]]]},"scopeBoundary":{"type":"Polygon","coordinates":[[[116.34,40.04],[116.35,40.04],[116.35,40.05],[116.34,40.05],[116.34,40.04]]]},"taskBoundary":{"type":"Polygon","coordinates":[[[116.341,40.041],[116.349,40.041],[116.349,40.049],[116.341,40.049],[116.341,40.041]]]}}',
  '{"minPhotos":2,"minAudio":0}',
  '{"taskNo":"DEMO-GROUND-103","name":"新林地植物样点调查","executionMethod":"GROUND"}', 2, NOW(3)),
 (9206, 9106, 'PUBLISHED', 1, 1,
  '{"workAreaName":"演示湿地D","workAreaBoundaryVersion":1,"workAreaBoundary":{"type":"Polygon","coordinates":[[[116.37,40.04],[116.38,40.04],[116.38,40.05],[116.37,40.05],[116.37,40.04]]]},"scopeBoundary":{"type":"Polygon","coordinates":[[[116.37,40.04],[116.38,40.04],[116.38,40.05],[116.37,40.05],[116.37,40.04]]]},"taskBoundary":{"type":"Polygon","coordinates":[[[116.371,40.041],[116.379,40.041],[116.379,40.049],[116.371,40.049],[116.371,40.041]]]}}',
  '{"drone":{"enabled":true,"surveyArea":{"type":"Polygon","coordinates":[[[116.372,40.042],[116.378,40.042],[116.378,40.048],[116.372,40.048],[116.372,40.042]]]},"takeoffPoint":{"type":"Point","coordinates":[116.3715,40.0415]},"landingPoint":{"type":"Point","coordinates":[116.3785,40.0485]},"imageRequirements":{"resolution":"20 MP","overlap":"70%","captureMode":"河岸往返航线"}}}',
  '{"taskNo":"DEMO-DRONE-203","name":"湿地东区无人机巡查","executionMethod":"DRONE"}', 4, NOW(3));
UPDATE field_task SET current_plan_id = 9201 WHERE id = 9101;
UPDATE field_task SET current_plan_id = 9202 WHERE id = 9102;
UPDATE field_task SET current_plan_id = 9203 WHERE id = 9103;
UPDATE field_task SET current_plan_id = 9204 WHERE id = 9104;
UPDATE field_task SET current_plan_id = 9205 WHERE id = 9105;
UPDATE field_task SET current_plan_id = 9206 WHERE id = 9106;

INSERT INTO plan_site(id, plan_id, code, name, site_type, order_no, geometry, must_visit,
                      arrival_radius_m, max_accuracy_m, min_photos, min_audio, instructions) VALUES
 (9301, 9201, 'P01', '林下鸟类观察点', 'POINT', 1, '{"type":"Point","coordinates":[116.304,40.004]}', 1, 50, 30, 1, 0, '记录鸟类活动和生境。'),
 (9302, 9201, 'P02', '林缘植物观察点', 'POINT', 2, '{"type":"Point","coordinates":[116.307,40.007]}', 1, 50, 30, 2, 0, '拍摄叶片和整体生境。'),
 (9303, 9202, 'L01', '北侧林缘样线', 'LINE', 1, '{"type":"LineString","coordinates":[[116.322,40.013],[116.325,40.015],[116.328,40.017]]}', 0, NULL, NULL, 0, 0, '沿林缘手工规划样线。'),
 (9304, 9202, 'L02', '南侧林缘样线', 'LINE', 2, '{"type":"LineString","coordinates":[[116.322,40.016],[116.325,40.014],[116.328,40.012]]}', 0, NULL, NULL, 0, 0, '完成后记录影像覆盖情况。'),
 (9305, 9203, 'P01', '湿地北岸样点', 'POINT', 1, '{"type":"Point","coordinates":[116.354,40.024]}', 1, 50, 30, 1, 1, '注意保留鸟鸣录音。'),
 (9306, 9203, 'P02', '芦苇边缘样点', 'POINT', 2, '{"type":"Point","coordinates":[116.357,40.027]}', 1, 60, 30, 1, 0, '记录个体数量与行为。'),
 (9307, 9204, 'L01', '湿地环线一', 'LINE', 1, '{"type":"LineString","coordinates":[[116.352,40.023],[116.355,40.025],[116.358,40.027]]}', 0, NULL, NULL, 0, 0, '原始影像关联到本架次。'),
 (9308, 9205, 'P01', '林地C中心样点', 'POINT', 1, '{"type":"Point","coordinates":[116.345,40.045]}', 1, 80, 30, 2, 0, '完成两张照片采集。'),
 (9309, 9206, 'L01', '湿地D东侧航线', 'LINE', 1, '{"type":"LineString","coordinates":[[116.372,40.043],[116.375,40.045],[116.378,40.047]]}', 0, NULL, NULL, 0, 0, '完成沿岸影像采集。');

-- 已开始的现场执行批次。
INSERT INTO field_execution(id, task_id, plan_id, started_by, started_at, ended_at, summary) VALUES
 (9401, 9101, 9201, 3, DATE_SUB(NOW(3), INTERVAL 3 HOUR), NULL, NULL),
 (9402, 9102, 9202, 9, DATE_SUB(NOW(3), INTERVAL 2 HOUR), NULL, NULL),
 (9403, 9103, 9203, 5, DATE_SUB(NOW(3), INTERVAL 1 DAY), NULL, '已完成湿地北岸和芦苇边缘复核。'),
 (9404, 9104, 9204, 5, DATE_SUB(NOW(3), INTERVAL 6 DAY), DATE_SUB(NOW(3), INTERVAL 5 DAY), '巡查完成并归档原始影像。'),
 (9405, 9106, 9206, 5, DATE_SUB(NOW(3), INTERVAL 90 MINUTE), NULL, NULL);

INSERT INTO position_record(id, execution_id, user_id, raw_longitude, raw_latitude, measured_at,
                            accuracy_m, source, coordinate_system, original_payload) VALUES
 (9451, 9401, 3, 116.3040010, 40.0040010, NOW(3), 8, 'TEST', 'WGS84', '{"demo":true,"note":"种子脚本模拟定位"}'),
 (9452, 9401, 3, 116.3070010, 40.0070010, DATE_SUB(NOW(3), INTERVAL 10 MINUTE), 9, 'TEST', 'WGS84', '{"demo":true,"note":"种子脚本模拟定位"}');
INSERT INTO arrival_check(id, execution_id, site_id, position_id, distance_m, inside_scope, accuracy_ok, result, reason) VALUES
 (9461, 9401, 9301, 9451, 0.15, 1, 1, 'PASSED', '种子演示：模拟定位位于样点范围内。'),
 (9462, 9401, 9302, 9452, 0.15, 1, 1, 'PASSED', '种子演示：模拟定位位于样点范围内。');

INSERT INTO flight_record(id, execution_id, operator_id, flight_no, started_at, ended_at, description, exception_note) VALUES
 (9701, 9402, 9, 'F01', DATE_SUB(NOW(3), INTERVAL 110 MINUTE), DATE_SUB(NOW(3), INTERVAL 80 MINUTE), '完成北侧林缘样线影像采集，天气晴。', NULL),
 (9702, 9402, 9, 'F02', DATE_SUB(NOW(3), INTERVAL 70 MINUTE), DATE_SUB(NOW(3), INTERVAL 50 MINUTE), '补拍南侧林缘，发现局部树冠遮挡。', '已在样线南段补拍。'),
 (9703, 9404, 5, 'F01', DATE_SUB(NOW(3), INTERVAL 6 DAY), DATE_SUB(NOW(3), INTERVAL 6 DAY) + INTERVAL 22 MINUTE, '完成芦苇荡环线巡查。', NULL),
 (9704, 9405, 5, 'F01', DATE_SUB(NOW(3), INTERVAL 50 MINUTE), DATE_SUB(NOW(3), INTERVAL 25 MINUTE), '已完成湿地东岸第一架次影像采集。', NULL);

INSERT INTO task_submission(id, execution_id, submitted_by, submission_no, summary, result_snapshot, status) VALUES
 (9501, 9403, 5, 1, '完成湿地样点复核，照片和鸟鸣录音已关联。', '{"demo":true,"requiredSiteCount":2,"passedSiteCount":2}', 'PENDING'),
 (9502, 9404, 5, 1, '完成芦苇荡巡查，原始影像已随架次保存。', '{"demo":true,"requiredSiteCount":0,"passedSiteCount":0}', 'APPROVED');
INSERT INTO task_acceptance(submission_id, reviewer_id, decision, opinion, check_snapshot) VALUES
 (9502, 4, 'APPROVE', '演示验收通过：计划、架次和媒体记录完整。', '{"demo":true,"planVersion":1,"flightCount":1}');

-- 文件元数据关联到无人机架次与成果提交；实体文件由 install_demo_media.ps1 放入 storage root。
INSERT INTO file_record(id, uploaded_by, original_name, storage_key, mime_type, size_bytes, sha256, source_credit) VALUES
 (9601, 9, 'deer-in-forest.jpg', 'demo/test/deer-in-forest.jpg', 'image/jpeg', 5141305, '930861FE8CEE2DDC96D1AD8829C6F66EAA82C7ED995251DBEF6150F75905361D', 'Lahar jadav；Wikimedia Commons；CC BY-SA 4.0；原图来源见测试媒体文件/README.txt'),
 (9602, 5, 'flower-plant.jpg', 'demo/test/flower-plant.jpg', 'image/jpeg', 3167814, '3F522EC2895C5447F140C607D46E62231F5C61B04465B97D845D32930A649982', 'M Bash Ne；Wikimedia Commons；CC0 1.0；原图来源见测试媒体文件/README.txt'),
 (9603, 5, 'chiffchaff-song.mp3', 'demo/test/chiffchaff-song.mp3', 'audio/mpeg', 911899, 'B04299AF9E5C65F93FAEF4E14B9D55D9444FDF9F14B13673CAA86FADF60A5F03', 'Marie-Lan Taÿ Pamart；Xeno-canto XC466033；Wikimedia Commons；CC BY-SA 4.0；来源见测试媒体文件/README.txt'),
 (9604, 9, 'bird-call-baerum.mp3', 'demo/test/bird-call-baerum.mp3', 'audio/mpeg', 374452, '7CE35F474A617E8967E6543B8F4690E39DBC0EDEDD70EA3D966458F849DE0ABC', 'Ryan Hodnett；Wikimedia Commons；CC BY-SA 4.0；来源见测试媒体文件/README.txt');
INSERT INTO file_relation(file_id, target_type, target_id, usage_code) VALUES
 (9601, 'FLIGHT_RECORD', 9701, 'ORIGINAL_IMAGE'),
 (9604, 'FLIGHT_RECORD', 9702, 'ORIGINAL_AUDIO'),
 (9602, 'TASK_SUBMISSION', 9501, 'ORIGINAL_IMAGE'),
 (9603, 'TASK_SUBMISSION', 9501, 'ORIGINAL_AUDIO'),
 (9601, 'TASK_SUBMISSION', 9502, 'ORIGINAL_IMAGE');

COMMIT;
