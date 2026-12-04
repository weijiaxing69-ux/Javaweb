-- 成员4（community）本地演示数据。所有坐标/位置为构造测试数据，非实测。
-- 账号密码均为 123456（BCrypt 哈希与全组一致），仅用于课程演示。
-- 依赖：01_基础表.sql、03_基础角色种子.sql 已执行；可与 05_fieldwork_demo.sql 共存。
SET NAMES utf8mb4;
START TRANSACTION;

-- ============ 演示账号 ============
-- cm_admin：超级管理员（若已存在则复用）；cm_expert_a/cm_expert_b：专家；cm_user_a/cm_user_b/cm_user_c：普通用户
INSERT INTO sys_user(username,password_hash,display_name,status) VALUES('cm_admin','$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC','社区演示管理员','ACTIVE') ON DUPLICATE KEY UPDATE username=VALUES(username);
INSERT INTO sys_user(username,password_hash,display_name,status) VALUES('cm_expert_a','$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC','植物方向专家甲','ACTIVE') ON DUPLICATE KEY UPDATE username=VALUES(username);
INSERT INTO sys_user(username,password_hash,display_name,status) VALUES('cm_expert_b','$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC','动物方向专家乙','ACTIVE') ON DUPLICATE KEY UPDATE username=VALUES(username);
INSERT INTO sys_user(username,password_hash,display_name,status) VALUES('cm_user_a','$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC','社区演示用户甲','ACTIVE') ON DUPLICATE KEY UPDATE username=VALUES(username);
INSERT INTO sys_user(username,password_hash,display_name,status) VALUES('cm_user_b','$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC','社区演示用户乙','ACTIVE') ON DUPLICATE KEY UPDATE username=VALUES(username);
INSERT INTO sys_user(username,password_hash,display_name,status) VALUES('cm_user_c','$2a$10$uWNWVvHeZnPfMQZtyfJUlelY2bjulcsyHMxxFOq97.ovyDloAIgKC','社区演示用户丙','ACTIVE') ON DUPLICATE KEY UPDATE username=VALUES(username);

SET @admin=(SELECT id FROM sys_user WHERE username='cm_admin');
SET @expA=(SELECT id FROM sys_user WHERE username='cm_expert_a');
SET @expB=(SELECT id FROM sys_user WHERE username='cm_expert_b');
SET @userA=(SELECT id FROM sys_user WHERE username='cm_user_a');
SET @userB=(SELECT id FROM sys_user WHERE username='cm_user_b');
SET @userC=(SELECT id FROM sys_user WHERE username='cm_user_c');

-- 角色
INSERT INTO sys_user_role(user_id,role_id,granted_by,granted_at) SELECT @admin,id,@admin,NOW(3) FROM sys_role WHERE role_code='SUPER_ADMIN' ON DUPLICATE KEY UPDATE role_id=VALUES(role_id);
INSERT INTO sys_user_role(user_id,role_id,granted_by,granted_at) SELECT @userA,id,@admin,NOW(3) FROM sys_role WHERE role_code='REGISTERED_USER' ON DUPLICATE KEY UPDATE role_id=VALUES(role_id);
INSERT INTO sys_user_role(user_id,role_id,granted_by,granted_at) SELECT @userB,id,@admin,NOW(3) FROM sys_role WHERE role_code='REGISTERED_USER' ON DUPLICATE KEY UPDATE role_id=VALUES(role_id);
INSERT INTO sys_user_role(user_id,role_id,granted_by,granted_at) SELECT @userC,id,@admin,NOW(3) FROM sys_role WHERE role_code='REGISTERED_USER' ON DUPLICATE KEY UPDATE role_id=VALUES(role_id);

-- ============ 专家申请 + 认证（EXPERT 角色） ============
-- 专家甲：已通过（通过申请->创建 expert_profile->授予 EXPERT）
INSERT INTO expert_application(user_id,application_no,direction,biography,status,reviewed_by,reviewed_at,review_note)
SELECT @expA,1,'植物分类与鉴定','多年植物分类研究经历，擅长北方常见木本植物鉴定。','APPROVED',@admin,NOW(3),'资料齐全，通过'
WHERE NOT EXISTS(SELECT 1 FROM expert_application WHERE user_id=@expA AND application_no=1);
SET @appA=(SELECT id FROM expert_application WHERE user_id=@expA AND application_no=1);
INSERT INTO expert_profile(user_id,direction,biography,status,last_approved_application_id,approved_at)
VALUES(@expA,'植物分类与鉴定','多年植物分类研究经历，擅长北方常见木本植物鉴定。','ACTIVE',@appA,NOW(3))
ON DUPLICATE KEY UPDATE user_id=VALUES(user_id);
INSERT INTO sys_user_role(user_id,role_id,granted_by,granted_at) SELECT @expA,id,@admin,NOW(3) FROM sys_role WHERE role_code='EXPERT' ON DUPLICATE KEY UPDATE role_id=VALUES(role_id);

-- 专家乙：已通过（动物方向）
INSERT INTO expert_application(user_id,application_no,direction,biography,status,reviewed_by,reviewed_at,review_note)
SELECT @expB,1,'动物学与鸟类鉴定','鸟类声纹与影像鉴定方向，参与过鸟类多样性调查。','APPROVED',@admin,NOW(3),'通过'
WHERE NOT EXISTS(SELECT 1 FROM expert_application WHERE user_id=@expB AND application_no=1);
SET @appB=(SELECT id FROM expert_application WHERE user_id=@expB AND application_no=1);
INSERT INTO expert_profile(user_id,direction,biography,status,last_approved_application_id,approved_at)
VALUES(@expB,'动物学与鸟类鉴定','鸟类声纹与影像鉴定方向，参与过鸟类多样性调查。','ACTIVE',@appB,NOW(3))
ON DUPLICATE KEY UPDATE user_id=VALUES(user_id);
INSERT INTO sys_user_role(user_id,role_id,granted_by,granted_at) SELECT @expB,id,@admin,NOW(3) FROM sys_role WHERE role_code='EXPERT' ON DUPLICATE KEY UPDATE role_id=VALUES(role_id);

-- 用户丙：待审核申请（用于演示管理员审核流程）
INSERT INTO expert_application(user_id,application_no,direction,biography,status)
SELECT @userC,1,'昆虫学','昆虫分类爱好者，申请专家资格。','PENDING'
WHERE NOT EXISTS(SELECT 1 FROM expert_application WHERE user_id=@userC AND application_no=1);

-- ============ 社区帖子（10 条，覆盖三种分类 + 审核状态） ============
-- 已公开帖子：post + post_revision(APPROVED) + published_revision_id
INSERT INTO post(author_id,category,status,published_at)
SELECT @userA,'NOTE','PUBLISHED',NOW(3) WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userA AND category='NOTE' LIMIT 1);
SET @post1=(SELECT id FROM post WHERE author_id=@userA AND category='NOTE' ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post1,1,'校园银杏观察记录','今天在校园东侧观察到几株银杏，叶片金黄，果实已成熟。附图为现场拍摄。','APPROVED') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);
UPDATE post SET published_revision_id=(SELECT id FROM post_revision WHERE post_id=@post1 AND revision_no=1), status='PUBLISHED' WHERE id=@post1;

INSERT INTO post(author_id,category,status,published_at)
SELECT @userB,'SCIENCE','PUBLISHED',NOW(3) WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userB AND category='SCIENCE' LIMIT 1);
SET @post2=(SELECT id FROM post WHERE author_id=@userB AND category='SCIENCE' ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post2,1,'如何区分喜鹊与灰喜鹊','从体型、尾羽和叫声三方面对比两种常见鸟类。','APPROVED') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);
UPDATE post SET published_revision_id=(SELECT id FROM post_revision WHERE post_id=@post2 AND revision_no=1), status='PUBLISHED' WHERE id=@post2;

INSERT INTO post(author_id,category,status,published_at)
SELECT @userA,'IDENTIFICATION','PUBLISHED',NOW(3) WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userA AND category='IDENTIFICATION' LIMIT 1);
SET @post3=(SELECT id FROM post WHERE author_id=@userA AND category='IDENTIFICATION' ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post3,1,'求鉴定：这是哪种蕨类？','在潮湿林下发现，叶背有孢子囊群，求专家帮忙鉴定。','APPROVED') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);
UPDATE post SET published_revision_id=(SELECT id FROM post_revision WHERE post_id=@post3 AND revision_no=1), status='PUBLISHED' WHERE id=@post3;

INSERT INTO post(author_id,category,status,published_at)
SELECT @userB,'NOTE','PUBLISHED',NOW(3) WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userB AND category='NOTE' LIMIT 1);
SET @post4=(SELECT id FROM post WHERE author_id=@userB AND category='NOTE' ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post4,1,'湿地观鸟笔记','清晨在湿地公园记录到白鹭、苍鹭等多种水鸟。','APPROVED') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);
UPDATE post SET published_revision_id=(SELECT id FROM post_revision WHERE post_id=@post4 AND revision_no=1), status='PUBLISHED' WHERE id=@post4;

INSERT INTO post(author_id,category,status,published_at)
SELECT @userC,'SCIENCE','PUBLISHED',NOW(3) WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userC AND category='SCIENCE' LIMIT 1);
SET @post5=(SELECT id FROM post WHERE author_id=@userC AND category='SCIENCE' ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post5,1,'城市常见行道树图鉴','整理了悬铃木、银杏、国槐等常见行道树的识别要点。','APPROVED') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);
UPDATE post SET published_revision_id=(SELECT id FROM post_revision WHERE post_id=@post5 AND revision_no=1), status='PUBLISHED' WHERE id=@post5;

INSERT INTO post(author_id,category,status,published_at)
SELECT @userA,'NOTE','PUBLISHED',NOW(3) WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userA AND category='NOTE' AND id<>@post1 LIMIT 1);
SET @post6=(SELECT id FROM post WHERE author_id=@userA AND category='NOTE' AND id<>@post1 ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post6,1,'山桃开花记录','记录校园山桃的花期与物候变化。','APPROVED') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);
UPDATE post SET published_revision_id=(SELECT id FROM post_revision WHERE post_id=@post6 AND revision_no=1), status='PUBLISHED' WHERE id=@post6;

INSERT INTO post(author_id,category,status,published_at)
SELECT @userB,'IDENTIFICATION','PUBLISHED',NOW(3) WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userB AND category='IDENTIFICATION' LIMIT 1);
SET @post7=(SELECT id FROM post WHERE author_id=@userB AND category='IDENTIFICATION' ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post7,1,'求鉴定：校园里的猫头鹰','夜晚听到叫声并拍到模糊影像，求鉴定种类。','APPROVED') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);
UPDATE post SET published_revision_id=(SELECT id FROM post_revision WHERE post_id=@post7 AND revision_no=1), status='PUBLISHED' WHERE id=@post7;

INSERT INTO post(author_id,category,status,published_at)
SELECT @userC,'NOTE','PUBLISHED',NOW(3) WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userC AND category='NOTE' LIMIT 1);
SET @post8=(SELECT id FROM post WHERE author_id=@userC AND category='NOTE' ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post8,1,'秋季蘑菇观察','雨后树林里的蘑菇种类记录。','APPROVED') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);
UPDATE post SET published_revision_id=(SELECT id FROM post_revision WHERE post_id=@post8 AND revision_no=1), status='PUBLISHED' WHERE id=@post8;

-- 待审核帖子（演示审核流程）
INSERT INTO post(author_id,category,status) SELECT @userA,'SCIENCE','PENDING' WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userA AND category='SCIENCE' LIMIT 1);
SET @post9=(SELECT id FROM post WHERE author_id=@userA AND category='SCIENCE' ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post9,1,'植物标本制作入门','介绍植物标本的采集与压制方法（待审核）。','PENDING') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);

-- 草稿帖子
INSERT INTO post(author_id,category,status) SELECT @userB,'NOTE','DRAFT' WHERE NOT EXISTS(SELECT 1 FROM post WHERE author_id=@userB AND status='DRAFT' LIMIT 1);
SET @post10=(SELECT id FROM post WHERE author_id=@userB AND status='DRAFT' ORDER BY id LIMIT 1);
INSERT INTO post_revision(post_id,revision_no,title,body,status) VALUES(@post10,1,'草稿：周末观鸟计划','计划周末前往湿地，先整理目标鸟种清单。','DRAFT') ON DUPLICATE KEY UPDATE post_id=VALUES(post_id);

-- ============ 评论与点赞 ============
-- 评论表无唯一键，用 NOT EXISTS 保证脚本幂等（可重复执行不产生重复数据）
INSERT INTO comment(post_id,author_id,content,status)
SELECT @post1,@userB,'拍得很清楚，银杏确实到结果期了。','VISIBLE'
WHERE NOT EXISTS(SELECT 1 FROM comment WHERE post_id=@post1 AND author_id=@userB AND content='拍得很清楚，银杏确实到结果期了。');
INSERT INTO comment(post_id,author_id,content,status)
SELECT @post1,@userC,'学到了，感谢分享！','VISIBLE'
WHERE NOT EXISTS(SELECT 1 FROM comment WHERE post_id=@post1 AND author_id=@userC AND content='学到了，感谢分享！');
INSERT INTO comment(post_id,author_id,content,status)
SELECT @post2,@userA,'喜鹊的尾羽确实更长，叫声也更响亮。','VISIBLE'
WHERE NOT EXISTS(SELECT 1 FROM comment WHERE post_id=@post2 AND author_id=@userA AND content='喜鹊的尾羽确实更长，叫声也更响亮。');
INSERT INTO post_like(post_id,user_id,is_active) VALUES(@post1,@userB,1) ON DUPLICATE KEY UPDATE is_active=VALUES(is_active);
INSERT INTO post_like(post_id,user_id,is_active) VALUES(@post1,@userC,1) ON DUPLICATE KEY UPDATE is_active=VALUES(is_active);
INSERT INTO post_like(post_id,user_id,is_active) VALUES(@post2,@userA,1) ON DUPLICATE KEY UPDATE is_active=VALUES(is_active);

-- ============ 举报（1 条待处理，用于演示管理员处理） ============
INSERT INTO report(reporter_id,post_id,reason,status) SELECT @userB,@post8,'怀疑内容存在物种鉴定错误，请管理员核实。','PENDING' WHERE NOT EXISTS(SELECT 1 FROM report WHERE reporter_id=@userB AND post_id=@post8);

-- ============ 专家问题（10 条，覆盖完整状态机） ============
INSERT INTO expert_question(asker_id,title,background,assigned_expert_id,status) SELECT @userA,'这株植物的主要特征如何判断？','上传了一张叶片照片，不确定是哪种植物，想了解判断要点。',(SELECT id FROM expert_profile WHERE user_id=@expA),'ANSWERED' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userA AND title LIKE '这株植物%' LIMIT 1);
SET @q1=(SELECT id FROM expert_question WHERE asker_id=@userA AND title LIKE '这株植物%' ORDER BY id LIMIT 1);
INSERT INTO expert_message(question_id,author_id,message_type,content)
SELECT @q1,@expA,'REPLY','根据叶形与叶缘特征，初步判断为山桃，建议补充花或果实照片进一步确认。'
WHERE NOT EXISTS(SELECT 1 FROM expert_message WHERE question_id=@q1 AND author_id=@expA AND content='根据叶形与叶缘特征，初步判断为山桃，建议补充花或果实照片进一步确认。');

INSERT INTO expert_question(asker_id,title,background,assigned_expert_id,status) SELECT @userB,'这是哪种鸟类？','夜晚录到一段叫声，想请专家鉴定。',(SELECT id FROM expert_profile WHERE user_id=@expB),'PROCESSING' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userB AND title LIKE '这是哪种鸟类%' LIMIT 1);
SET @q2=(SELECT id FROM expert_question WHERE asker_id=@userB AND title LIKE '这是哪种鸟类%' ORDER BY id LIMIT 1);

INSERT INTO expert_question(asker_id,title,background,assigned_expert_id,status) SELECT @userC,'如何区分几种常见松树？','在公园看到几种松树，分不清具体种类。',(SELECT id FROM expert_profile WHERE user_id=@expA),'WAITING_SUPPLEMENT' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userC AND title LIKE '如何区分几种常见松树%' LIMIT 1);
SET @q3=(SELECT id FROM expert_question WHERE asker_id=@userC AND title LIKE '如何区分几种常见松树%' ORDER BY id LIMIT 1);
INSERT INTO expert_message(question_id,author_id,message_type,content)
SELECT @q3,@expA,'REQUEST_SUPPLEMENT','请补充针叶长度和是否成束生长的照片。'
WHERE NOT EXISTS(SELECT 1 FROM expert_message WHERE question_id=@q3 AND author_id=@expA AND content='请补充针叶长度和是否成束生长的照片。');

INSERT INTO expert_question(asker_id,title,background,assigned_expert_id,status) SELECT @userA,'这只昆虫是害虫还是益虫？','在菜地拍到一只甲虫，想了解其习性。',(SELECT id FROM expert_profile WHERE user_id=@expB),'PENDING_ACCEPT' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userA AND title LIKE '这只昆虫%' LIMIT 1);
SET @q4=(SELECT id FROM expert_question WHERE asker_id=@userA AND title LIKE '这只昆虫%' ORDER BY id LIMIT 1);

INSERT INTO expert_question(asker_id,title,background,status) SELECT @userB,'如何提交有效的野外观察记录？','想规范地记录野外观察，希望了解平台要求。',NULL,'UNASSIGNED' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userB AND title LIKE '如何提交有效的野外观察记录%' LIMIT 1);

INSERT INTO expert_question(asker_id,title,background,assigned_expert_id,status) SELECT @userC,'植物叶片发黄是什么原因？','阳台植物叶片变黄，想了解养护问题。',(SELECT id FROM expert_profile WHERE user_id=@expA),'CLOSED' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userC AND title LIKE '植物叶片发黄%' LIMIT 1);

INSERT INTO expert_question(asker_id,title,background,assigned_expert_id,status) SELECT @userA,'求鉴定水鸟种类','在湖边拍到一种水鸟。',(SELECT id FROM expert_profile WHERE user_id=@expB),'ANSWERED' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userA AND title LIKE '求鉴定水鸟种类%' LIMIT 1);
SET @q7=(SELECT id FROM expert_question WHERE asker_id=@userA AND title LIKE '求鉴定水鸟种类%' ORDER BY id LIMIT 1);
INSERT INTO expert_message(question_id,author_id,message_type,content)
SELECT @q7,@expB,'REPLY','根据体态和喙形判断为小白鹭。'
WHERE NOT EXISTS(SELECT 1 FROM expert_message WHERE question_id=@q7 AND author_id=@expB AND content='根据体态和喙形判断为小白鹭。');

INSERT INTO expert_question(asker_id,title,background,assigned_expert_id,status) SELECT @userB,'如何做植物标本？','想做一份植物标本用于学习。',(SELECT id FROM expert_profile WHERE user_id=@expA),'PROCESSING' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userB AND title LIKE '如何做植物标本%' LIMIT 1);

INSERT INTO expert_question(asker_id,title,background,assigned_expert_id,status) SELECT @userC,'这种菌类可以食用吗？','在野外发现一种蘑菇，想知道是否可食用。',(SELECT id FROM expert_profile WHERE user_id=@expA),'WAITING_SUPPLEMENT' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userC AND title LIKE '这种菌类可以食用吗%' LIMIT 1);

INSERT INTO expert_question(asker_id,title,background,assigned_expert_id,status) SELECT @userA,'如何识别常见候鸟？','想学习候鸟识别的基础知识。',(SELECT id FROM expert_profile WHERE user_id=@expB),'UNASSIGNED' WHERE NOT EXISTS(SELECT 1 FROM expert_question WHERE asker_id=@userA AND title LIKE '如何识别常见候鸟%' LIMIT 1);

-- ============ 专业复核（专家对观察/识别任务的独立结论） ============
-- 复核需要依赖成员3的 observation/identify_task，此处用占位：若无观察数据则跳过
INSERT INTO verification(expert_user_id,observation_id,conclusion,opinion)
SELECT @expA,o.id,'CONFIRMED','根据叶片形态确认该观察物种为银杏。'
FROM observation o WHERE o.deleted_at IS NULL AND o.species_id IS NULL LIMIT 1;
-- 若上述 INSERT 因无 observation 而未插入任何行，这里保证脚本不报错（MySQL 允许空结果集 INSERT ... SELECT）

COMMIT;
