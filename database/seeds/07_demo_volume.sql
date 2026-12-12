-- 课程设计演示数据补充：样本 60、观察 20、社区帖子 10、专家问题 10、计划点 8。
-- 全部为构造的测试数据；样本不附带真实媒体文件，仅用于统计与列表演示。
-- 注意：本脚本可重复执行会重复插入，请在空数据集上只执行一次。
SET NAMES utf8mb4;
START TRANSACTION;

CREATE TEMPORARY TABLE tmp_n(n INT PRIMARY KEY);
INSERT INTO tmp_n(n) SELECT 1 AS n UNION ALL SELECT 2 AS n UNION ALL SELECT 3 AS n UNION ALL SELECT 4 AS n UNION ALL SELECT 5 AS n UNION ALL SELECT 6 AS n UNION ALL SELECT 7 AS n UNION ALL SELECT 8 AS n UNION ALL SELECT 9 AS n UNION ALL SELECT 10 AS n UNION ALL SELECT 11 AS n UNION ALL SELECT 12 AS n UNION ALL SELECT 13 AS n UNION ALL SELECT 14 AS n UNION ALL SELECT 15 AS n UNION ALL SELECT 16 AS n UNION ALL SELECT 17 AS n UNION ALL SELECT 18 AS n UNION ALL SELECT 19 AS n UNION ALL SELECT 20 AS n UNION ALL SELECT 21 AS n UNION ALL SELECT 22 AS n UNION ALL SELECT 23 AS n UNION ALL SELECT 24 AS n UNION ALL SELECT 25 AS n UNION ALL SELECT 26 AS n UNION ALL SELECT 27 AS n UNION ALL SELECT 28 AS n UNION ALL SELECT 29 AS n UNION ALL SELECT 30 AS n UNION ALL SELECT 31 AS n UNION ALL SELECT 32 AS n UNION ALL SELECT 33 AS n UNION ALL SELECT 34 AS n UNION ALL SELECT 35 AS n UNION ALL SELECT 36 AS n UNION ALL SELECT 37 AS n UNION ALL SELECT 38 AS n UNION ALL SELECT 39 AS n UNION ALL SELECT 40 AS n UNION ALL SELECT 41 AS n UNION ALL SELECT 42 AS n UNION ALL SELECT 43 AS n UNION ALL SELECT 44 AS n UNION ALL SELECT 45 AS n UNION ALL SELECT 46 AS n UNION ALL SELECT 47 AS n UNION ALL SELECT 48 AS n UNION ALL SELECT 49 AS n UNION ALL SELECT 50 AS n UNION ALL SELECT 51 AS n UNION ALL SELECT 52 AS n UNION ALL SELECT 53 AS n UNION ALL SELECT 54 AS n UNION ALL SELECT 55 AS n UNION ALL SELECT 56 AS n UNION ALL SELECT 57 AS n UNION ALL SELECT 58 AS n UNION ALL SELECT 59 AS n UNION ALL SELECT 60 AS n;

-- 1. 文件记录（60 条，图像与音频各 30 条）
INSERT INTO file_record(uploaded_by, original_name, storage_key, mime_type, size_bytes, sha256, source_credit)
SELECT 1,
       CONCAT('demo-sample-', n, IF(n % 2 = 0, '.jpg', '.wav')),
       CONCAT('demo/sample-', n, IF(n % 2 = 0, '.jpg', '.wav')),
       IF(n % 2 = 0, 'image/jpeg', 'audio/wav'),
       102400 + n * 1024,
       SHA2(CONCAT('senzhi-demo-file-', n), 256),
       '课程设计构造测试数据'
FROM tmp_n;

-- 2. 物种样本（60 条：图像 30、音频 30，其中 4 条待鉴定）
INSERT INTO species_sample(file_id, content_sha256, species_id, media_type,
                           organization_id, work_area_id, created_by, collected_at,
                           review_status, visibility)
SELECT f.id, f.sha256,
       CASE WHEN n <= 56 THEN (SELECT MIN(id) FROM species) + ((n - 1) % 30) ELSE NULL END,
       IF(n % 2 = 0, 'IMAGE', 'AUDIO'),
       IF(n % 2 = 0, 1, 2),
       1 + (n % 3),
       IF(n % 3 = 0, 3, 5),
       DATE_SUB(NOW(3), INTERVAL n DAY),
       'APPROVED',
       IF(n % 3 = 0, 'PUBLIC', 'ORG')
FROM tmp_n n
JOIN file_record f ON f.storage_key = CONCAT('demo/sample-', n.n, IF(n.n % 2 = 0, '.jpg', '.wav'));

-- 3. 观察记录（20 条，其中 3 条待鉴定）
INSERT INTO observation(recorder_id, organization_id, species_id, provisional_name,
                        observed_at, habitat, quantity, description,
                        longitude, latitude, location_source, public_region,
                        work_area_id, visibility, status)
SELECT IF(n % 2 = 0, 3, 5),
       IF(n % 2 = 0, 1, 2),
       CASE WHEN n <= 17 THEN (SELECT MIN(id) FROM species) + ((n * 3) % 30) ELSE NULL END,
       CASE WHEN n > 17 THEN '待鉴定' ELSE NULL END,
       DATE_SUB(NOW(3), INTERVAL n * 2 DAY),
       CASE n % 3 WHEN 0 THEN '山地针阔混交林' WHEN 1 THEN '城市绿地与行道树' ELSE '浅水湿地与滩涂' END,
       1 + (n % 5),
       '课程设计构造的观察记录，用于列表与统计演示。',
       116.3500000 + (n % 7) * 0.004,
       40.0100000 + (n % 5) * 0.003,
       CASE n % 3 WHEN 0 THEN 'GPS' WHEN 1 THEN 'MANUAL' ELSE 'MAP' END,
       '北京市海淀区',
       1 + (n % 3),
       'ORG',
       CASE WHEN n % 4 = 0 THEN 'DRAFT' WHEN n % 3 = 0 THEN 'APPROVED' ELSE 'SUBMITTED' END
FROM tmp_n WHERE n <= 20;

-- 4. 社区帖子（10 篇，均公开）
INSERT INTO post(author_id, category, status, simhash, published_at)
VALUES (2, 'NOTE', 'PUBLISHED', 1000000, DATE_SUB(NOW(3), INTERVAL 1 DAY)),
(3, 'SCIENCE', 'PUBLISHED', 1007919, DATE_SUB(NOW(3), INTERVAL 2 DAY)),
(4, 'IDENTIFICATION', 'PUBLISHED', 1015838, DATE_SUB(NOW(3), INTERVAL 3 DAY)),
(5, 'NOTE', 'PUBLISHED', 1023757, DATE_SUB(NOW(3), INTERVAL 4 DAY)),
(6, 'SCIENCE', 'PUBLISHED', 1031676, DATE_SUB(NOW(3), INTERVAL 5 DAY)),
(2, 'NOTE', 'PUBLISHED', 1039595, DATE_SUB(NOW(3), INTERVAL 6 DAY)),
(3, 'IDENTIFICATION', 'PUBLISHED', 1047514, DATE_SUB(NOW(3), INTERVAL 7 DAY)),
(4, 'SCIENCE', 'PUBLISHED', 1055433, DATE_SUB(NOW(3), INTERVAL 8 DAY)),
(5, 'NOTE', 'PUBLISHED', 1063352, DATE_SUB(NOW(3), INTERVAL 9 DAY)),
(6, 'SCIENCE', 'PUBLISHED', 1071271, DATE_SUB(NOW(3), INTERVAL 10 DAY));
SET @first_post := LAST_INSERT_ID();
CREATE TEMPORARY TABLE tmp_post(seq INT PRIMARY KEY, post_id BIGINT);
INSERT INTO tmp_post(seq, post_id) SELECT n, @first_post + n - 1 FROM tmp_n WHERE n <= 10;

-- 4.1 每篇帖子生成一个已通过的公开版本
INSERT INTO post_revision(post_id, revision_no, title, body, status, created_at)
SELECT p.post_id, 1, t.title, t.body, 'APPROVED', NOW(3)
FROM tmp_post p JOIN (
  SELECT 1 AS seq, '校园银杏观察记录：东门第三棵开始转黄' AS title, '今天上午在东门拍到银杏，叶片由绿转黄，树下落果较多。连续三年记录这棵树，今年变色比去年晚约一周。' AS body
  UNION ALL SELECT 2 AS seq, '城市绿地中的鸟类多样性：三年观察小结' AS title, '通过固定样线调查，记录到校园及周边鸟类 23 种，其中留鸟 15 种、冬候鸟 5 种、夏候鸟 3 种。' AS body
  UNION ALL SELECT 3 AS seq, '求鉴定：林下这种蕨类是什么' AS title, '叶片二回羽状，孢子囊群沿叶脉排列，暂定名可能是蹄盖蕨类，请专家确认。' AS body
  UNION ALL SELECT 4 AS seq, '雨后林地真菌记录' AS title, '雨后两小时进入样地，记录到多种大型真菌，拍摄时保留生境信息与基质。' AS body
  UNION ALL SELECT 5 AS seq, '野外记录中的位置信息怎么写才规范' AS title, '建议记录坐标系、定位来源、精度与时间；人工补位要单独说明，不能当作 GPS 实测。' AS body
  UNION ALL SELECT 6 AS seq, '红外相机第一周素材整理' AS title, '布设三台红外相机，首周有效触发 42 次，以小型兽类和鸟类为主。' AS body
  UNION ALL SELECT 7 AS seq, '这是哪种鸻鹬？' AS title, '水边滩涂拍摄，体色偏灰，腿较长，飞行时可见白色翼带。' AS body
  UNION ALL SELECT 8 AS seq, '如何区分相似的两种柳莺' AS title, '可从眉纹、翅斑、鸣声和栖息层位四个方面综合判断，单凭体色容易误判。' AS body
  UNION ALL SELECT 9 AS seq, '样线调查记录规范示例' AS title, '样线长度 1.5 公里，速度约 2 公里每小时，记录天气、能见度与干扰类型。' AS body
  UNION ALL SELECT 10 AS seq, '校园古树名木的初步普查' AS title, '对校内挂牌古树进行定位与生长状况记录，为后续养护提供基础数据。' AS body
) t ON t.seq = p.seq;
UPDATE post p JOIN tmp_post tp ON tp.post_id = p.id
SET p.published_revision_id = (SELECT MIN(r.id) FROM post_revision r WHERE r.post_id = p.id)
WHERE p.published_revision_id IS NULL;

-- 5. 专家问题（10 条，覆盖待分配/待接收/处理中/已答复/已关闭）
INSERT INTO expert_question(asker_id, title, background, assigned_expert_id, status, is_public, created_at)
VALUES (6, '这株植物是珙桐吗？叶片和苞片如何区分', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', NULL, 'UNASSIGNED', 1, DATE_SUB(NOW(3), INTERVAL 1 DAY)),
(6, '林下蕨类鉴定：孢子囊群排列方式怎么判断', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', NULL, 'UNASSIGNED', 0, DATE_SUB(NOW(3), INTERVAL 2 DAY)),
(6, '水边这类涉禽如何区分于相似物种', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', NULL, 'UNASSIGNED', 1, DATE_SUB(NOW(3), INTERVAL 3 DAY)),
(6, '鸟类鸣声辨识时环境噪声太大怎么办', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', NULL, 'UNASSIGNED', 0, DATE_SUB(NOW(3), INTERVAL 4 DAY)),
(6, '野外记录中人工补位的坐标应该怎么标注', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', (SELECT MIN(id) FROM expert_profile), 'PENDING_ACCEPT', 1, DATE_SUB(NOW(3), INTERVAL 5 DAY)),
(6, '观察记录提交后多久能进入专家复核', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', (SELECT MIN(id) FROM expert_profile), 'PENDING_ACCEPT', 0, DATE_SUB(NOW(3), INTERVAL 6 DAY)),
(6, '样线调查的点位间距如何设计更合理', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', (SELECT MIN(id) FROM expert_profile), 'PROCESSING', 1, DATE_SUB(NOW(3), INTERVAL 7 DAY)),
(6, '红外相机布设高度对小型兽类记录的影响', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', (SELECT MIN(id) FROM expert_profile), 'PROCESSING', 0, DATE_SUB(NOW(3), INTERVAL 8 DAY)),
(6, '植物样本照片需要拍摄哪些部位', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', (SELECT MIN(id) FROM expert_profile), 'ANSWERED', 1, DATE_SUB(NOW(3), INTERVAL 9 DAY)),
(6, '同一区域多次观察如何避免重复计数', '课程设计构造的提问背景：在校园绿地与林下样地观察记录中遇到该问题。', (SELECT MIN(id) FROM expert_profile), 'CLOSED', 0, DATE_SUB(NOW(3), INTERVAL 10 DAY));

-- 6. 计划点：为已存在的演示已发布计划补充 8 个。
-- 新库如果没有 task_plan（演示任务未创建），这一段会自动跳过，不影响其他数据。
INSERT INTO plan_site(plan_id, code, name, site_type, order_no, geometry, must_visit, arrival_radius_m, max_accuracy_m, min_photos, min_audio, instructions)
SELECT demo.plan_id, demo.code, demo.name, demo.site_type, demo.order_no, demo.geometry,
       demo.must_visit, demo.arrival_radius_m, demo.max_accuracy_m,
       demo.min_photos, demo.min_audio, demo.instructions
FROM (
  SELECT 1 AS plan_id, 'DEMO-P1' AS code, '演示计划点 1' AS name, 'POINT' AS site_type, 10 AS order_no,
         '{"type": "Point", "coordinates": [116.35000, 40.01000]}' AS geometry, 1 AS must_visit,
         50.00 AS arrival_radius_m, 30.00 AS max_accuracy_m, 1 AS min_photos, 0 AS min_audio, '课程设计构造的计划点' AS instructions
  UNION ALL SELECT 3, 'DEMO-P2', '演示计划点 2', 'POINT', 11, '{"type": "Point", "coordinates": [116.35200, 40.01150]}', 1, 50.00, 30.00, 1, 0, '课程设计构造的计划点'
  UNION ALL SELECT 1, 'DEMO-P3', '演示计划点 3', 'POINT', 12, '{"type": "Point", "coordinates": [116.35400, 40.01300]}', 1, 50.00, 30.00, 1, 0, '课程设计构造的计划点'
  UNION ALL SELECT 3, 'DEMO-P4', '演示计划点 4', 'POINT', 13, '{"type": "Point", "coordinates": [116.35600, 40.01450]}', 1, 50.00, 30.00, 1, 0, '课程设计构造的计划点'
  UNION ALL SELECT 1, 'DEMO-P5', '演示计划点 5', 'POINT', 14, '{"type": "Point", "coordinates": [116.35800, 40.01600]}', 1, 50.00, 30.00, 1, 0, '课程设计构造的计划点'
  UNION ALL SELECT 3, 'DEMO-P6', '演示计划点 6', 'POINT', 15, '{"type": "Point", "coordinates": [116.36000, 40.01750]}', 1, 50.00, 30.00, 1, 0, '课程设计构造的计划点'
  UNION ALL SELECT 1, 'DEMO-P7', '演示计划点 7', 'POINT', 16, '{"type": "Point", "coordinates": [116.36200, 40.01900]}', 1, 50.00, 30.00, 1, 0, '课程设计构造的计划点'
  UNION ALL SELECT 3, 'DEMO-P8', '演示计划点 8', 'POINT', 17, '{"type": "Point", "coordinates": [116.36400, 40.02050]}', 1, 50.00, 30.00, 1, 0, '课程设计构造的计划点'
) demo
WHERE EXISTS (SELECT 1 FROM task_plan tp WHERE tp.id = demo.plan_id);

DROP TEMPORARY TABLE tmp_post;
DROP TEMPORARY TABLE tmp_n;
COMMIT;