-- 8个只读普通视图；MySQL 8.0.16+；不创建独立统计库。

-- 视图不自动鉴权，不经由前端直连数据库；Java必须过滤本人/单位/角色和公开范围。

-- 视图没有所需日期/范围维度时，对基础表带相同过滤重新聚合，不能事后用不完整维度猜算。

-- 知识模块使用：物种详情页的“样本图片/音频/记录”计数来自这个视图。
-- 只统计已审核且未删除的样本，避免把待审数据暴露给普通用户。
CREATE OR REPLACE SQL SECURITY INVOKER VIEW `v_species_sample_counts` AS
SELECT s.id AS species_id,s.name_zh,s.category,
 COALESCE(m.image_count,0) AS image_count,COALESCE(m.audio_count,0) AS audio_count,
 COALESCE(m.sample_count,0) AS sample_count
FROM species s LEFT JOIN (
 SELECT species_id,SUM(media_type='IMAGE') AS image_count,SUM(media_type='AUDIO') AS audio_count,COUNT(*) AS sample_count
 FROM species_sample WHERE deleted_at IS NULL AND review_status='APPROVED' AND species_id IS NOT NULL GROUP BY species_id
) m ON m.species_id=s.id
WHERE s.deleted_at IS NULL AND s.review_status='APPROVED';

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `v_unidentified_sample_counts` AS
SELECT organization_id,work_area_id,media_type,review_status,COUNT(*) AS sample_count
FROM species_sample WHERE deleted_at IS NULL AND species_id IS NULL
GROUP BY organization_id,work_area_id,media_type,review_status;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `v_plan_site_progress` AS
WITH arrivals AS (
 SELECT ac.execution_id,ac.site_id,1 AS arrival_passed
 FROM arrival_check ac JOIN position_record p ON p.id=ac.position_id
 WHERE ac.result='PASSED' AND ac.inside_scope=1 AND ac.accuracy_ok=1 AND p.source IN ('GPS','SYSTEM')
 GROUP BY ac.execution_id,ac.site_id
), materials AS (
 SELECT o.execution_id,o.site_id,
 COUNT(DISTINCT CASE WHEN ss.media_type='IMAGE' THEN ss.file_id END) AS photo_count,
 COUNT(DISTINCT CASE WHEN ss.media_type='AUDIO' THEN ss.file_id END) AS audio_count
 FROM observation o JOIN observation_sample os ON os.observation_id=o.id
 JOIN species_sample ss ON ss.id=os.sample_id JOIN file_record f ON f.id=ss.file_id
 WHERE o.deleted_at IS NULL AND o.status IN ('SUBMITTED','APPROVED') AND ss.deleted_at IS NULL
 AND f.deleted_at IS NULL AND o.execution_id IS NOT NULL AND o.site_id IS NOT NULL
 GROUP BY o.execution_id,o.site_id
), waivers AS (
 SELECT execution_id,site_id,MAX(waive_arrival) AS waive_arrival,MAX(waive_material) AS waive_material
 FROM field_exception WHERE status='APPROVED' AND site_id IS NOT NULL GROUP BY execution_id,site_id
)
SELECT e.id AS execution_id,e.task_id,e.plan_id,p.id AS site_id,p.code,p.must_visit,
 COALESCE(a.arrival_passed,0) AS arrival_passed,COALESCE(m.photo_count,0) AS photo_count,
 COALESCE(m.audio_count,0) AS audio_count,COALESCE(w.waive_arrival,0) AS waive_arrival,
 COALESCE(w.waive_material,0) AS waive_material,
 CASE WHEN (COALESCE(a.arrival_passed,0)=1 OR COALESCE(w.waive_arrival,0)=1)
 AND ((COALESCE(m.photo_count,0)>=p.min_photos AND COALESCE(m.audio_count,0)>=p.min_audio)
 OR COALESCE(w.waive_material,0)=1) THEN 1 ELSE 0 END AS is_complete
FROM field_execution e JOIN plan_site p ON p.plan_id=e.plan_id AND p.site_type='POINT'
LEFT JOIN arrivals a ON a.execution_id=e.id AND a.site_id=p.id
LEFT JOIN materials m ON m.execution_id=e.id AND m.site_id=p.id
LEFT JOIN waivers w ON w.execution_id=e.id AND w.site_id=p.id;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `v_execution_progress` AS
SELECT e.id AS execution_id,e.task_id,e.plan_id,COUNT(p.site_id) AS point_count,
 COALESCE(SUM(p.must_visit=1),0) AS required_count,
 COALESCE(SUM(p.must_visit=1 AND p.is_complete=1),0) AS completed_required_count,
 CASE WHEN COALESCE(SUM(p.must_visit=1),0)=0 THEN NULL ELSE
 ROUND(100.0*SUM(p.must_visit=1 AND p.is_complete=1)/SUM(p.must_visit=1),2) END AS progress_percent
FROM field_execution e LEFT JOIN v_plan_site_progress p ON p.execution_id=e.id
GROUP BY e.id,e.task_id,e.plan_id;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `v_task_state_counts` AS
SELECT p.organization_id,t.project_id,t.work_area_id,t.subarea_id,DATE(t.created_at) AS created_date,t.status,COUNT(*) AS task_count
FROM field_task t JOIN project p ON p.id=t.project_id
WHERE t.deleted_at IS NULL AND p.deleted_at IS NULL
GROUP BY p.organization_id,t.project_id,t.work_area_id,t.subarea_id,DATE(t.created_at),t.status;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `v_work_area_summary` AS
SELECT w.id AS work_area_id,w.organization_id,w.name,
 COALESCE(s.n,0) AS subarea_count,COALESCE(t.n,0) AS task_count,
 COALESCE(o.n,0) AS observation_count,COALESCE(m.n,0) AS sample_count
FROM work_area w
LEFT JOIN (SELECT work_area_id,COUNT(*) n FROM subarea WHERE deleted_at IS NULL GROUP BY work_area_id) s ON s.work_area_id=w.id
LEFT JOIN (SELECT work_area_id,COUNT(*) n FROM field_task WHERE deleted_at IS NULL GROUP BY work_area_id) t ON t.work_area_id=w.id
LEFT JOIN (SELECT work_area_id,COUNT(*) n FROM observation WHERE deleted_at IS NULL AND status='APPROVED' GROUP BY work_area_id) o ON o.work_area_id=w.id
LEFT JOIN (SELECT work_area_id,COUNT(*) n FROM species_sample WHERE deleted_at IS NULL AND review_status='APPROVED' GROUP BY work_area_id) m ON m.work_area_id=w.id
WHERE w.deleted_at IS NULL;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `v_expert_pending_questions` AS
SELECT q.id AS question_id,ep.user_id AS expert_user_id,q.asker_id,q.title,q.status,q.created_at
FROM expert_question q JOIN expert_profile ep ON ep.id=q.assigned_expert_id
JOIN sys_user u ON u.id=ep.user_id
WHERE q.deleted_at IS NULL AND ep.status='ACTIVE' AND u.status='ACTIVE' AND u.deleted_at IS NULL
AND q.status IN ('PENDING_ACCEPT','PROCESSING','WAITING_SUPPLEMENT');

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `v_user_organization` AS
SELECT u.id AS user_id,u.display_name,o.id AS organization_id,o.name AS organization_name,
 m.duty,m.status AS member_status
FROM org_member m JOIN sys_user u ON u.id=m.user_id JOIN organization o ON o.id=m.organization_id
WHERE u.deleted_at IS NULL AND o.deleted_at IS NULL;
