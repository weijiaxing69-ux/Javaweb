-- 初始化固定登录角色；不创建游客账号，不内置任何用户/密码。
-- 知识模块主要使用：REGISTERED_USER（浏览/收藏/提问）、
-- EXPERT（审核物种、文章、知识关系）、SYSTEM_ADMIN（维护分类树和节点）。
INSERT INTO sys_role (role_code, role_name) VALUES
 ('REGISTERED_USER','注册用户'),
 ('EXPERT','专家'),
 ('FIELD_WORKER','作业人员'),
 ('ORG_MANAGER','单位管理者'),
 ('SYSTEM_ADMIN','系统管理员'),
 ('SUPER_ADMIN','超级管理员')
ON DUPLICATE KEY UPDATE role_name=VALUES(role_name);

-- 首位SUPER_ADMIN通过受控的离线初始化流程创建用户并写入sys_user_role。
-- 不可通过公开注册获得SUPER_ADMIN；最后一个有效超级管理员不能禁用、降权或删除。
