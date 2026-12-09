-- 森知平台最终设计 2026-12-01；MySQL 8.0.16+（CHECK需生效）

-- 在一个已创建的空业务库中执行；本脚本不删除数据库、不自动创建账号。

-- 52张基础表，外键统一在建表后添加，以处理计划/帖子公开版本等循环引用。

SET NAMES utf8mb4;

CREATE TABLE `sys_user` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `username` VARCHAR(64) NOT NULL COMMENT '登录账号',
  `password_hash` VARCHAR(255) NOT NULL COMMENT 'BCrypt等密码哈希',
  `display_name` VARCHAR(80) NOT NULL COMMENT '姓名',
  `email` VARCHAR(254) NULL COMMENT '邮箱',
  `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '账号状态；取值 ACTIVE,DISABLED',
  `auth_version` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '授权版本，变更后旧会话失效',
  `reset_token_hash` VARCHAR(128) NULL COMMENT '密码重置凭证哈希',
  `reset_expires_at` DATETIME(3) NULL COMMENT '重置凭证过期时间',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`username`),
  UNIQUE KEY `uq_2` (`email`),
  CONSTRAINT `ck_sys_user_1` CHECK (status IN ('ACTIVE','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户';

CREATE TABLE `sys_role` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `role_code` VARCHAR(32) NOT NULL COMMENT 'REGISTERED_USER/EXPERT/FIELD_WORKER/ORG_MANAGER/SYSTEM_ADMIN/SUPER_ADMIN',
  `role_name` VARCHAR(64) NOT NULL COMMENT '显示名称',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色';

CREATE TABLE `sys_user_role` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '被授权用户',
  `role_id` BIGINT UNSIGNED NOT NULL COMMENT '角色',
  `granted_by` BIGINT UNSIGNED NOT NULL COMMENT '授权人',
  `granted_at` DATETIME(3) NOT NULL COMMENT '授权时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`user_id`, `role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户角色';

CREATE TABLE `organization` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `name` VARCHAR(160) NOT NULL COMMENT '单位名称',
  `description` TEXT NULL COMMENT '简介',
  `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '单位状态；取值 ACTIVE,DISABLED',
  `created_by` BIGINT UNSIGNED NOT NULL COMMENT '创建人',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_organization_1` CHECK (status IN ('ACTIVE','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='单位';

CREATE TABLE `org_member` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `organization_id` BIGINT UNSIGNED NOT NULL COMMENT '所属单位',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '成员',
  `duty` VARCHAR(32) NOT NULL COMMENT '单位内职责；取值 MANAGER,WORKER',
  `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '成员状态；取值 ACTIVE,DISABLED',
  `joined_at` DATETIME(3) NOT NULL COMMENT '加入时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`organization_id`, `user_id`),
  KEY `ix_1` (`user_id`, `status`),
  CONSTRAINT `ck_org_member_1` CHECK (duty IN ('MANAGER','WORKER')),
  CONSTRAINT `ck_org_member_2` CHECK (status IN ('ACTIVE','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='单位成员';

CREATE TABLE `expert_profile` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '已认证专家用户',
  `direction` VARCHAR(160) NOT NULL COMMENT '已审核专业方向',
  `biography` TEXT NULL COMMENT '已审核简介',
  `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '专家有效状态；取值 ACTIVE,SUSPENDED',
  `last_approved_application_id` BIGINT UNSIGNED NOT NULL COMMENT '当前生效资格来源申请',
  `approved_at` DATETIME(3) NULL COMMENT '当前资格批准时间',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`user_id`),
  CONSTRAINT `ck_expert_profile_1` CHECK (status IN ('ACTIVE','SUSPENDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='当前专家资料';

CREATE TABLE `expert_application` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '申请用户',
  `application_no` INT UNSIGNED NOT NULL COMMENT '该用户申请批次',
  `direction` VARCHAR(160) NOT NULL COMMENT '申请专业方向',
  `biography` TEXT NULL COMMENT '申请简介',
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '申请状态；取值 PENDING,APPROVED,RETURNED,REJECTED',
  `reviewed_by` BIGINT UNSIGNED NULL COMMENT '实际审核人',
  `reviewed_at` DATETIME(3) NULL COMMENT '审核时间',
  `review_note` TEXT NULL COMMENT '审核意见',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`user_id`, `application_no`),
  KEY `ix_1` (`user_id`, `status`),
  KEY `ix_2` (`status`, `created_at`),
  CONSTRAINT `ck_expert_application_1` CHECK (status IN ('PENDING','APPROVED','RETURNED','REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='专家资格申请';

CREATE TABLE `notification` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `recipient_id` BIGINT UNSIGNED NOT NULL COMMENT '接收人',
  `event_type` VARCHAR(64) NOT NULL COMMENT '事件类型',
  `target_type` VARCHAR(32) NOT NULL COMMENT '业务对象类型',
  `target_id` BIGINT UNSIGNED NOT NULL COMMENT '业务对象编号',
  `content` TEXT NOT NULL COMMENT '通知内容',
  `read_at` DATETIME(3) NULL COMMENT '已读时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`recipient_id`, `read_at`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='站内通知';

CREATE TABLE `operation_log` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `actor_id` BIGINT UNSIGNED NULL COMMENT '实际操作者，系统事件可空',
  `actor_role` VARCHAR(32) NULL COMMENT '执行身份',
  `action` VARCHAR(80) NOT NULL COMMENT '如IDENTIFY_API_CALL/LOGIN/DELETE',
  `target_type` VARCHAR(32) NULL COMMENT '对象类型',
  `target_id` BIGINT UNSIGNED NULL COMMENT '对象编号',
  `result` VARCHAR(32) NOT NULL COMMENT '执行结果；取值 SUCCESS,FAILURE,PARTIAL',
  `duration_ms` INT UNSIGNED NULL COMMENT '耗时毫秒',
  `provider_code` VARCHAR(64) NULL COMMENT '外部服务标识',
  `error_code` VARCHAR(64) NULL COMMENT '错误码',
  `detail` JSON NULL COMMENT '失败项、调用模式等已脱敏详情',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`actor_id`, `created_at`),
  KEY `ix_2` (`target_type`, `target_id`, `created_at`),
  KEY `ix_3` (`action`, `created_at`),
  CONSTRAINT `ck_operation_log_1` CHECK (result IN ('SUCCESS','FAILURE','PARTIAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作及接口调用日志';

CREATE TABLE `business_history` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `target_type` VARCHAR(32) NOT NULL COMMENT '对象类型',
  `target_id` BIGINT UNSIGNED NOT NULL COMMENT '对象编号',
  `actor_id` BIGINT UNSIGNED NOT NULL COMMENT '实际操作者',
  `actor_role` VARCHAR(32) NOT NULL COMMENT '实际执行身份',
  `from_state` VARCHAR(32) NULL COMMENT '原状态',
  `to_state` VARCHAR(32) NULL COMMENT '新状态',
  `reason` TEXT NULL COMMENT '原因',
  `before_snapshot` JSON NULL COMMENT '变更前快照',
  `after_snapshot` JSON NULL COMMENT '变更后快照',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`target_type`, `target_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='业务变更历史';

CREATE TABLE `taxon` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `parent_id` BIGINT UNSIGNED NULL COMMENT '父分类，根节点为空',
  `name_zh` VARCHAR(100) NOT NULL COMMENT '中文名',
  `scientific_name` VARCHAR(180) NOT NULL COMMENT '学名',
  `rank_code` VARCHAR(32) NOT NULL COMMENT '分类等级；取值 KINGDOM,PHYLUM,CLASS,ORDER,FAMILY,GENUS,SPECIES,OTHER',
  `source` TEXT NOT NULL COMMENT '分类来源',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '显示顺序',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`parent_id`, `sort_no`),
  KEY `ix_2` (`scientific_name`),
  CONSTRAINT `ck_taxon_1` CHECK (rank_code IN ('KINGDOM','PHYLUM','CLASS','ORDER','FAMILY','GENUS','SPECIES','OTHER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='分类节点';

CREATE TABLE `species` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `taxon_id` BIGINT UNSIGNED NOT NULL COMMENT '种级分类节点',
  `name_zh` VARCHAR(100) NOT NULL COMMENT '中文名',
  `scientific_name` VARCHAR(180) NOT NULL COMMENT '学名',
  `category` VARCHAR(32) NOT NULL COMMENT '动物或植物；取值 ANIMAL,PLANT',
  `habitat` TEXT NOT NULL COMMENT '生境',
  `morphology` TEXT NOT NULL COMMENT '形态特征',
  `introduction` TEXT NOT NULL COMMENT '简介',
  `source` TEXT NOT NULL COMMENT '资料来源',
  `protection_level` VARCHAR(80) NULL COMMENT '有明确来源才填写',
  `review_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '公开审核状态；取值 PENDING,APPROVED,RETURNED',
  `maintainer_id` BIGINT UNSIGNED NOT NULL COMMENT '维护人',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`taxon_id`),
  UNIQUE KEY `uq_2` (`scientific_name`),
  KEY `ix_1` (`category`, `review_status`, `deleted_at`),
  CONSTRAINT `ck_species_1` CHECK (category IN ('ANIMAL','PLANT')),
  CONSTRAINT `ck_species_2` CHECK (review_status IN ('PENDING','APPROVED','RETURNED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='物种';

CREATE TABLE `article` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `author_id` BIGINT UNSIGNED NOT NULL COMMENT '作者',
  `title` VARCHAR(200) NOT NULL COMMENT '标题',
  `body` TEXT NOT NULL COMMENT '正文',
  `source` TEXT NOT NULL COMMENT '资料来源',
  `status` VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '文章状态；取值 DRAFT,PENDING,PUBLISHED,RETURNED,OFFLINE',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_article_1` CHECK (status IN ('DRAFT','PENDING','PUBLISHED','RETURNED','OFFLINE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='科普文章与指南';

CREATE TABLE `knowledge_entity` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `entity_type` VARCHAR(32) NOT NULL COMMENT '节点类型；取值 SPECIES,OBSERVATION,ARTICLE,HABITAT,FOOD,OTHER',
  `name` VARCHAR(180) NOT NULL COMMENT '节点名称',
  `description` TEXT NULL COMMENT '简介',
  `source` TEXT NOT NULL COMMENT '来源',
  `species_id` BIGINT UNSIGNED NULL COMMENT '映射物种',
  `observation_id` BIGINT UNSIGNED NULL COMMENT '映射观察',
  `article_id` BIGINT UNSIGNED NULL COMMENT '映射文章',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`species_id`),
  UNIQUE KEY `uq_2` (`observation_id`),
  UNIQUE KEY `uq_3` (`article_id`),
  CONSTRAINT `ck_knowledge_entity_1` CHECK ((entity_type='SPECIES' AND species_id IS NOT NULL AND observation_id IS NULL AND article_id IS NULL) OR (entity_type='OBSERVATION' AND observation_id IS NOT NULL AND species_id IS NULL AND article_id IS NULL) OR (entity_type='ARTICLE' AND article_id IS NOT NULL AND species_id IS NULL AND observation_id IS NULL) OR (entity_type IN ('HABITAT','FOOD','OTHER') AND species_id IS NULL AND observation_id IS NULL AND article_id IS NULL)),
  CONSTRAINT `ck_knowledge_entity_2` CHECK (entity_type IN ('SPECIES','OBSERVATION','ARTICLE','HABITAT','FOOD','OTHER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识节点';

CREATE TABLE `knowledge_relation` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `subject_id` BIGINT UNSIGNED NOT NULL COMMENT '主体节点',
  `predicate` VARCHAR(64) NOT NULL COMMENT '关系类型',
  `object_id` BIGINT UNSIGNED NOT NULL COMMENT '客体节点',
  `source` TEXT NOT NULL COMMENT '关系来源',
  `review_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '审核状态；取值 PENDING,APPROVED,RETURNED',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`subject_id`, `predicate`, `object_id`),
  CONSTRAINT `ck_knowledge_relation_1` CHECK (subject_id <> object_id),
  CONSTRAINT `ck_knowledge_relation_2` CHECK (review_status IN ('PENDING','APPROVED','RETURNED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识关系';

CREATE TABLE `favorite` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '用户',
  `species_id` BIGINT UNSIGNED NOT NULL COMMENT '物种',
  `is_active` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否有效收藏',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`user_id`, `species_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='物种收藏';

CREATE TABLE `chat_session` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '所属用户',
  `title` VARCHAR(160) NOT NULL COMMENT '会话标题',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知道会话';

CREATE TABLE `chat_message` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `session_id` BIGINT UNSIGNED NOT NULL COMMENT '会话',
  `message_type` VARCHAR(32) NOT NULL COMMENT '消息类型；取值 USER,ASSISTANT',
  `content` TEXT NOT NULL COMMENT '消息内容',
  `answer_mode` VARCHAR(32) NULL COMMENT 'TEMPLATE/MOCK/API，提问为空',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`session_id`, `created_at`),
  CONSTRAINT `ck_chat_message_1` CHECK (message_type IN ('USER','ASSISTANT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='会话消息';

CREATE TABLE `answer_reference` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `message_id` BIGINT UNSIGNED NOT NULL COMMENT '回答消息',
  `entity_id` BIGINT UNSIGNED NOT NULL COMMENT '真实知识节点',
  `note` TEXT NULL COMMENT '引用说明',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`message_id`, `entity_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='回答引用';

CREATE TABLE `file_record` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `uploaded_by` BIGINT UNSIGNED NOT NULL COMMENT '上传人',
  `original_name` VARCHAR(255) NOT NULL COMMENT '原文件名',
  `storage_key` VARCHAR(255) NOT NULL COMMENT '服务端存储标识，不向前端返回绝对路径',
  `mime_type` VARCHAR(100) NOT NULL COMMENT '经内容校验的MIME',
  `size_bytes` BIGINT UNSIGNED NOT NULL COMMENT '文件字节数',
  `sha256` CHAR(64) NOT NULL COMMENT '内容摘要',
  `source_credit` TEXT NULL COMMENT '来源、作者与许可证',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`storage_key`),
  KEY `ix_1` (`sha256`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='媒体文件';

CREATE TABLE `file_relation` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `file_id` BIGINT UNSIGNED NOT NULL COMMENT '文件',
  `target_type` VARCHAR(32) NOT NULL COMMENT '目标类型；取值 EXPERT_APPLICATION,POST_REVISION,ARTICLE,EXPERT_QUESTION,EXPERT_MESSAGE,FLIGHT_RECORD,TASK_SUBMISSION',
  `target_id` BIGINT UNSIGNED NOT NULL COMMENT '业务目标编号',
  `usage_code` VARCHAR(32) NOT NULL COMMENT 'PROOF/ATTACHMENT/ORIGINAL/SNAPSHOT等',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`file_id`, `target_type`, `target_id`, `usage_code`),
  KEY `ix_1` (`target_type`, `target_id`),
  CONSTRAINT `ck_file_relation_1` CHECK (target_type IN ('EXPERT_APPLICATION','POST_REVISION','ARTICLE','EXPERT_QUESTION','EXPERT_MESSAGE','FLIGHT_RECORD','TASK_SUBMISSION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='业务附件关联';

CREATE TABLE `species_sample` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `file_id` BIGINT UNSIGNED NOT NULL COMMENT '对应媒体文件',
  `content_sha256` CHAR(64) NOT NULL COMMENT '对应文件内容摘要，服务端核对',
  `species_id` BIGINT UNSIGNED NULL COMMENT '待鉴定为空',
  `media_type` VARCHAR(32) NOT NULL COMMENT '介质类型；取值 IMAGE,AUDIO',
  `source_observation_id` BIGINT UNSIGNED NULL COMMENT '最初来源观察',
  `organization_id` BIGINT UNSIGNED NULL COMMENT '所属单位',
  `work_area_id` BIGINT UNSIGNED NULL COMMENT '采集作业区',
  `created_by` BIGINT UNSIGNED NOT NULL COMMENT '创建人',
  `collected_at` DATETIME(3) NULL COMMENT '采集时间',
  `review_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '审核状态；取值 PENDING,APPROVED,RETURNED',
  `visibility` VARCHAR(32) NOT NULL DEFAULT 'PRIVATE' COMMENT '公开范围；取值 PRIVATE,ORG,PUBLIC',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`file_id`),
  UNIQUE KEY `uq_2` (`content_sha256`),
  KEY `ix_1` (`species_id`, `media_type`, `review_status`, `deleted_at`),
  KEY `ix_2` (`work_area_id`, `collected_at`),
  CONSTRAINT `ck_species_sample_1` CHECK (media_type IN ('IMAGE','AUDIO')),
  CONSTRAINT `ck_species_sample_2` CHECK (review_status IN ('PENDING','APPROVED','RETURNED')),
  CONSTRAINT `ck_species_sample_3` CHECK (visibility IN ('PRIVATE','ORG','PUBLIC'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='物种样本';

CREATE TABLE `observation` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `recorder_id` BIGINT UNSIGNED NOT NULL COMMENT '记录人',
  `organization_id` BIGINT UNSIGNED NULL COMMENT '所属单位',
  `species_id` BIGINT UNSIGNED NULL COMMENT '待鉴定为空',
  `provisional_name` VARCHAR(100) NULL COMMENT '暂定名称',
  `observed_at` DATETIME(3) NOT NULL COMMENT '观察时间',
  `habitat` TEXT NOT NULL COMMENT '生境',
  `quantity` DECIMAL(12,2) NULL COMMENT '数量，未知可空',
  `description` TEXT NULL COMMENT '行为或现场描述',
  `longitude` DECIMAL(10,7) NULL COMMENT 'WGS84精确经度',
  `latitude` DECIMAL(9,7) NULL COMMENT 'WGS84精确纬度',
  `location_source` VARCHAR(32) NOT NULL COMMENT '位置来源；取值 GPS,SYSTEM,MAP,MANUAL,TEST',
  `coordinate_system` VARCHAR(16) NOT NULL DEFAULT 'WGS84' COMMENT '入库统一坐标系',
  `public_region` VARCHAR(160) NULL COMMENT '公开行政区或模糊位置',
  `work_area_id` BIGINT UNSIGNED NULL COMMENT '作业区',
  `execution_id` BIGINT UNSIGNED NULL COMMENT '现场执行',
  `site_id` BIGINT UNSIGNED NULL COMMENT '计划点',
  `flight_id` BIGINT UNSIGNED NULL COMMENT '无人机架次',
  `identify_task_id` BIGINT UNSIGNED NULL COMMENT '来源识别任务',
  `visibility` VARCHAR(32) NOT NULL DEFAULT 'PRIVATE' COMMENT '公开范围；取值 PRIVATE,ORG,PUBLIC',
  `status` VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '观察状态；取值 DRAFT,SUBMITTED,RETURNED,APPROVED',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`recorder_id`, `status`),
  KEY `ix_2` (`work_area_id`, `observed_at`),
  KEY `ix_3` (`execution_id`, `site_id`),
  CONSTRAINT `ck_observation_1` CHECK (quantity IS NULL OR quantity >= 0),
  CONSTRAINT `ck_observation_2` CHECK ((longitude IS NULL AND latitude IS NULL) OR (longitude BETWEEN -180 AND 180 AND latitude BETWEEN -90 AND 90)),
  CONSTRAINT `ck_observation_3` CHECK (location_source IN ('GPS','SYSTEM','MAP','MANUAL','TEST')),
  CONSTRAINT `ck_observation_4` CHECK (visibility IN ('PRIVATE','ORG','PUBLIC')),
  CONSTRAINT `ck_observation_5` CHECK (status IN ('DRAFT','SUBMITTED','RETURNED','APPROVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='观察记录';

CREATE TABLE `observation_sample` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `observation_id` BIGINT UNSIGNED NOT NULL COMMENT '观察',
  `sample_id` BIGINT UNSIGNED NOT NULL COMMENT '样本',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`observation_id`, `sample_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='观察样本关联';

CREATE TABLE `identify_task` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `submitted_by` BIGINT UNSIGNED NOT NULL COMMENT '提交人',
  `file_id` BIGINT UNSIGNED NOT NULL COMMENT '输入媒体',
  `task_type` VARCHAR(32) NOT NULL COMMENT '任务类型；取值 ANIMAL,PLANT,INDIVIDUAL,COUNT,AUDIO',
  `mode` VARCHAR(32) NOT NULL COMMENT '调用模式；取值 MOCK,API',
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态；取值 PENDING,PROCESSING,SUCCEEDED,FAILED',
  `provider_code` VARCHAR(64) NOT NULL COMMENT '服务来源',
  `completed_at` DATETIME(3) NULL COMMENT '完成时间',
  `failure_reason` TEXT NULL COMMENT '失败原因',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`submitted_by`, `created_at`),
  KEY `ix_2` (`status`, `created_at`),
  CONSTRAINT `ck_identify_task_1` CHECK (task_type IN ('ANIMAL','PLANT','INDIVIDUAL','COUNT','AUDIO')),
  CONSTRAINT `ck_identify_task_2` CHECK (mode IN ('MOCK','API')),
  CONSTRAINT `ck_identify_task_3` CHECK (status IN ('PENDING','PROCESSING','SUCCEEDED','FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='图像音频识别任务';

CREATE TABLE `identify_result` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `task_id` BIGINT UNSIGNED NOT NULL COMMENT '所属任务',
  `species_id` BIGINT UNSIGNED NULL COMMENT '匹配本地物种，可空',
  `candidate_name` VARCHAR(180) NULL COMMENT '供应商原候选名',
  `score` DECIMAL(8,6) NULL COMMENT '规范化分值0至1',
  `rank_no` INT UNSIGNED NOT NULL COMMENT '候选顺序',
  `individual_code` VARCHAR(100) NULL COMMENT '个体库编号',
  `target_count` INT UNSIGNED NULL COMMENT '计数结果',
  `annotation` JSON NULL COMMENT '矩形框及个体样本映射等结构化信息',
  `raw_result` JSON NULL COMMENT '脱敏原始响应',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`task_id`, `rank_no`),
  CONSTRAINT `ck_identify_result_1` CHECK (score IS NULL OR (score >= 0 AND score <= 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='识别结果';

CREATE TABLE `post` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `author_id` BIGINT UNSIGNED NOT NULL COMMENT '作者',
  `category` VARCHAR(32) NOT NULL COMMENT 'NOTE/SCIENCE/IDENTIFICATION',
  `observation_id` BIGINT UNSIGNED NULL COMMENT '关联观察',
  `status` VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '帖子状态；取值 DRAFT,PENDING,PUBLISHED,RETURNED,OFFLINE',
  `published_revision_id` BIGINT UNSIGNED NULL COMMENT '当前公开版本',
  `published_at` DATETIME(3) NULL COMMENT '发布时间',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_post_1` CHECK (status IN ('DRAFT','PENDING','PUBLISHED','RETURNED','OFFLINE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='社区帖子';

CREATE TABLE `post_revision` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `post_id` BIGINT UNSIGNED NOT NULL COMMENT '帖子',
  `revision_no` INT UNSIGNED NOT NULL COMMENT '版本号',
  `title` VARCHAR(200) NOT NULL COMMENT '标题',
  `body` TEXT NOT NULL COMMENT '正文',
  `status` VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '版本状态；取值 DRAFT,PENDING,APPROVED,RETURNED',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`post_id`, `revision_no`),
  CONSTRAINT `ck_post_revision_1` CHECK (status IN ('DRAFT','PENDING','APPROVED','RETURNED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='帖子内容版本';

CREATE TABLE `comment` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `post_id` BIGINT UNSIGNED NOT NULL COMMENT '帖子',
  `author_id` BIGINT UNSIGNED NOT NULL COMMENT '作者',
  `content` TEXT NOT NULL COMMENT '评论内容',
  `status` VARCHAR(32) NOT NULL DEFAULT 'VISIBLE' COMMENT '显示状态；取值 VISIBLE,HIDDEN',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_comment_1` CHECK (status IN ('VISIBLE','HIDDEN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='评论';

CREATE TABLE `post_like` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `post_id` BIGINT UNSIGNED NOT NULL COMMENT '帖子',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '点赞用户',
  `is_active` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '有效标志',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`post_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='帖子点赞';

CREATE TABLE `report` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `reporter_id` BIGINT UNSIGNED NOT NULL COMMENT '举报人',
  `post_id` BIGINT UNSIGNED NULL COMMENT '被举报帖子',
  `comment_id` BIGINT UNSIGNED NULL COMMENT '被举报评论',
  `reason` TEXT NOT NULL COMMENT '原因',
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '处理状态；取值 PENDING,RESOLVED,REJECTED',
  `handled_by` BIGINT UNSIGNED NULL COMMENT '处理人',
  `handle_note` TEXT NULL COMMENT '处理意见',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_report_1` CHECK ((post_id IS NOT NULL) + (comment_id IS NOT NULL) = 1),
  CONSTRAINT `ck_report_2` CHECK (status IN ('PENDING','RESOLVED','REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='举报';

CREATE TABLE `content_review` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `target_type` VARCHAR(32) NOT NULL COMMENT '对象类型；取值 POST_REVISION,ARTICLE,SPECIES,SAMPLE',
  `target_id` BIGINT UNSIGNED NOT NULL COMMENT '对象编号',
  `reviewer_id` BIGINT UNSIGNED NOT NULL COMMENT '实际审核人',
  `decision` VARCHAR(32) NOT NULL COMMENT '审核决定；取值 APPROVE,RETURN,REJECT,OFFLINE',
  `reason` TEXT NOT NULL COMMENT '处理意见',
  `reviewed_snapshot` JSON NOT NULL COMMENT '当次被审核内容快照',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`target_type`, `target_id`, `created_at`),
  CONSTRAINT `ck_content_review_1` CHECK (target_type IN ('POST_REVISION','ARTICLE','SPECIES','SAMPLE')),
  CONSTRAINT `ck_content_review_2` CHECK (decision IN ('APPROVE','RETURN','REJECT','OFFLINE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='内容与资格审核';

CREATE TABLE `expert_question` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `asker_id` BIGINT UNSIGNED NOT NULL COMMENT '提问人',
  `title` VARCHAR(200) NOT NULL COMMENT '标题',
  `background` TEXT NOT NULL COMMENT '背景',
  `assigned_expert_id` BIGINT UNSIGNED NULL COMMENT '当前受理专家',
  `status` VARCHAR(32) NOT NULL DEFAULT 'UNASSIGNED' COMMENT '问题状态；取值 UNASSIGNED,PENDING_ACCEPT,PROCESSING,WAITING_SUPPLEMENT,ANSWERED,CLOSED',
  `is_public` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否授权公开',
  `source_identify_id` BIGINT UNSIGNED NULL COMMENT '来源识别',
  `source_observation_id` BIGINT UNSIGNED NULL COMMENT '来源观察',
  `source_message_id` BIGINT UNSIGNED NULL COMMENT '来源智能回答',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`assigned_expert_id`, `status`),
  CONSTRAINT `ck_expert_question_1` CHECK ((source_identify_id IS NOT NULL) + (source_observation_id IS NOT NULL) + (source_message_id IS NOT NULL) <= 1),
  CONSTRAINT `ck_expert_question_2` CHECK (status IN ('UNASSIGNED','PENDING_ACCEPT','PROCESSING','WAITING_SUPPLEMENT','ANSWERED','CLOSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='专家问题与分派';

CREATE TABLE `expert_message` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `question_id` BIGINT UNSIGNED NOT NULL COMMENT '问题',
  `author_id` BIGINT UNSIGNED NOT NULL COMMENT '实际发言人',
  `message_type` VARCHAR(32) NOT NULL COMMENT '消息类型；取值 REPLY,SUPPLEMENT,REQUEST_SUPPLEMENT',
  `content` TEXT NOT NULL COMMENT '答复、补充或补充要求',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`question_id`, `created_at`),
  CONSTRAINT `ck_expert_message_1` CHECK (message_type IN ('REPLY','SUPPLEMENT','REQUEST_SUPPLEMENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='专家答复与补充';

CREATE TABLE `verification` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `expert_user_id` BIGINT UNSIGNED NOT NULL COMMENT '实际鉴定账号',
  `question_id` BIGINT UNSIGNED NULL COMMENT '关联咨询问题',
  `observation_id` BIGINT UNSIGNED NULL COMMENT '观察对象',
  `identify_task_id` BIGINT UNSIGNED NULL COMMENT '识别对象',
  `conclusion` VARCHAR(32) NOT NULL COMMENT '结论；取值 CONFIRMED,NEED_MATERIAL,UNCERTAIN',
  `concluded_species_id` BIGINT UNSIGNED NULL COMMENT '确定物种，可空',
  `opinion` TEXT NOT NULL COMMENT '判断依据与意见',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_verification_1` CHECK ((observation_id IS NOT NULL) + (identify_task_id IS NOT NULL) = 1),
  CONSTRAINT `ck_verification_2` CHECK (conclusion IN ('CONFIRMED','NEED_MATERIAL','UNCERTAIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='专业复核结论';

CREATE TABLE `project` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `organization_id` BIGINT UNSIGNED NOT NULL COMMENT '所属单位',
  `manager_id` BIGINT UNSIGNED NOT NULL COMMENT '负责人',
  `name` VARCHAR(180) NOT NULL COMMENT '项目名称',
  `description` TEXT NULL COMMENT '调查目标',
  `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态；取值 ACTIVE,ARCHIVED',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_project_1` CHECK (status IN ('ACTIVE','ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='调查项目';

CREATE TABLE `project_member` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `project_id` BIGINT UNSIGNED NOT NULL COMMENT '调查项目',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '参与成员',
  `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态；取值 ACTIVE,DISABLED',
  `joined_at` DATETIME(3) NOT NULL COMMENT '加入项目时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_project_member_project_user` (`project_id`, `user_id`),
  KEY `ix_project_member_user_status` (`user_id`, `status`),
  CONSTRAINT `ck_project_member_status` CHECK (status IN ('ACTIVE','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='调查项目参与成员';

CREATE TABLE `work_area` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `organization_id` BIGINT UNSIGNED NOT NULL COMMENT '所属单位',
  `manager_id` BIGINT UNSIGNED NOT NULL COMMENT '负责人',
  `name` VARCHAR(160) NOT NULL COMMENT '名称',
  `habitat` TEXT NOT NULL COMMENT '生境',
  `key_species` TEXT NULL COMMENT '重点动植物',
  `admin_region` VARCHAR(160) NOT NULL COMMENT '行政区',
  `center_longitude` DECIMAL(10,7) NOT NULL COMMENT 'WGS84经度',
  `center_latitude` DECIMAL(9,7) NOT NULL COMMENT 'WGS84纬度',
  `center_measured_at` DATETIME(3) NULL COMMENT '中心点设备测量时间',
  `center_accuracy_m` DECIMAL(10,2) NULL COMMENT '中心点定位精度米数',
  `center_source_reason` VARCHAR(1000) NULL COMMENT '地图、手工或模拟来源说明',
  `center_source` VARCHAR(32) NOT NULL DEFAULT 'MANUAL' COMMENT '中心点来源；GPS,SYSTEM,MAP,MANUAL,TEST',
  `boundary_shape` VARCHAR(16) NOT NULL DEFAULT 'POLYGON' COMMENT '边界形状；RECTANGLE,CIRCLE,POLYGON',
  `boundary_radius_m` DECIMAL(12,2) NULL COMMENT '圆形边界半径（米）',
  `status` VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '区域状态；取值 DRAFT,ACTIVE,DISABLED',
  `boundary_version` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '当前边界版本',
  `boundary` JSON NOT NULL COMMENT 'WGS84 GeoJSON几何',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_work_area_1` CHECK (center_longitude BETWEEN -180 AND 180),
  CONSTRAINT `ck_work_area_2` CHECK (center_latitude BETWEEN -90 AND 90),
  CONSTRAINT `ck_work_area_3` CHECK (status IN ('DRAFT','ACTIVE','DISABLED')),
  CONSTRAINT `ck_work_area_4` CHECK (center_source IN ('GPS','SYSTEM','MAP','MANUAL','TEST')),
  CONSTRAINT `ck_work_area_5` CHECK (boundary_shape IN ('RECTANGLE','CIRCLE','POLYGON')),
  CONSTRAINT `ck_work_area_6` CHECK ((boundary_shape='CIRCLE' AND boundary_radius_m > 0) OR (boundary_shape<>'CIRCLE' AND boundary_radius_m IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作业区';

CREATE TABLE `work_area_boundary_version` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `work_area_id` BIGINT UNSIGNED NOT NULL COMMENT '作业区',
  `version_no` INT UNSIGNED NOT NULL COMMENT '不可变边界版本',
  `center_longitude` DECIMAL(10,7) NOT NULL COMMENT 'WGS84中心经度',
  `center_latitude` DECIMAL(9,7) NOT NULL COMMENT 'WGS84中心纬度',
  `measured_at` DATETIME(3) NULL COMMENT '中心点设备测量时间',
  `accuracy_m` DECIMAL(10,2) NULL COMMENT '定位精度米数',
  `source_reason` VARCHAR(1000) NULL COMMENT '地图、手工或模拟来源说明',
  `source` VARCHAR(32) NOT NULL COMMENT '中心点/边界输入来源',
  `coordinate_system` VARCHAR(16) NOT NULL DEFAULT 'WGS84' COMMENT '保存坐标系',
  `shape_type` VARCHAR(16) NOT NULL COMMENT 'RECTANGLE,CIRCLE,POLYGON',
  `radius_m` DECIMAL(12,2) NULL COMMENT '圆形边界半径（米）',
  `boundary` JSON NOT NULL COMMENT 'WGS84 GeoJSON Polygon快照',
  `created_by` BIGINT UNSIGNED NOT NULL COMMENT '创建版本的实际操作者',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '版本生成时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_work_area_boundary_version` (`work_area_id`,`version_no`),
  KEY `ix_work_area_boundary_created` (`work_area_id`,`created_at`),
  CONSTRAINT `ck_work_area_boundary_version_lon` CHECK (center_longitude BETWEEN -180 AND 180),
  CONSTRAINT `ck_work_area_boundary_version_lat` CHECK (center_latitude BETWEEN -90 AND 90),
  CONSTRAINT `ck_work_area_boundary_version_source` CHECK (source IN ('GPS','SYSTEM','MAP','MANUAL','TEST'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作业区不可变边界版本';

CREATE TABLE `project_work_area` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `project_id` BIGINT UNSIGNED NOT NULL COMMENT '项目',
  `work_area_id` BIGINT UNSIGNED NOT NULL COMMENT '作业区',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`project_id`, `work_area_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='项目作业区关联';

CREATE TABLE `subarea` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `work_area_id` BIGINT UNSIGNED NOT NULL COMMENT '父作业区',
  `manager_id` BIGINT UNSIGNED NOT NULL COMMENT '负责人',
  `code` VARCHAR(40) NOT NULL COMMENT '区内编号',
  `name` VARCHAR(160) NOT NULL COMMENT '名称',
  `boundary` JSON NOT NULL COMMENT 'WGS84边界',
  `boundary_version` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '当前边界版本',
  `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态；取值 ACTIVE,DISABLED',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`work_area_id`, `code`),
  CONSTRAINT `ck_subarea_1` CHECK (status IN ('ACTIVE','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作业分区';

CREATE TABLE `field_task` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `project_id` BIGINT UNSIGNED NOT NULL COMMENT '项目',
  `work_area_id` BIGINT UNSIGNED NOT NULL COMMENT '作业区',
  `subarea_id` BIGINT UNSIGNED NULL COMMENT '分区，可空代表整个区域',
  `leader_id` BIGINT UNSIGNED NOT NULL COMMENT '负责人',
  `target_species_id` BIGINT UNSIGNED NULL COMMENT '待鉴定可空',
  `task_no` VARCHAR(48) NOT NULL COMMENT '任务编号',
  `name` VARCHAR(180) NOT NULL COMMENT '名称',
  `method` VARCHAR(32) NOT NULL COMMENT '地面或无人机；取值 GROUND,DRONE',
  `priority` VARCHAR(32) NOT NULL DEFAULT 'NORMAL' COMMENT '优先级；取值 LOW,NORMAL,HIGH',
  `starts_at` DATETIME(3) NOT NULL COMMENT '计划开始',
  `ends_at` DATETIME(3) NOT NULL COMMENT '计划结束',
  `objective` TEXT NOT NULL COMMENT '调查目标',

  `status` VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '任务状态；取值 DRAFT,PENDING_ACCEPT,PENDING_START,RUNNING,PENDING_REVIEW,NEEDS_CORRECTION,COMPLETED,CANCELLED,ARCHIVED',
  `current_plan_id` BIGINT UNSIGNED NULL COMMENT '当前发布计划',
  `deleted_at` DATETIME(3) NULL COMMENT '逻辑删除时间，空表示有效',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`task_no`),
  KEY `ix_1` (`work_area_id`, `status`),
  KEY `ix_2` (`project_id`, `starts_at`),
  CONSTRAINT `ck_field_task_1` CHECK (ends_at > starts_at),
  CONSTRAINT `ck_field_task_2` CHECK (method IN ('GROUND','DRONE')),
  CONSTRAINT `ck_field_task_3` CHECK (priority IN ('LOW','NORMAL','HIGH')),
  CONSTRAINT `ck_field_task_4` CHECK (status IN ('DRAFT','PENDING_ACCEPT','PENDING_START','RUNNING','PENDING_REVIEW','NEEDS_CORRECTION','COMPLETED','CANCELLED','ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='调查任务';

CREATE TABLE `task_assignee` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `task_id` BIGINT UNSIGNED NOT NULL COMMENT '任务',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '执行人',
  `accept_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '接收状态；取值 PENDING,ACCEPTED,REJECTED',
  `responded_at` DATETIME(3) NULL COMMENT '响应时间',
  `reason` TEXT NULL COMMENT '拒收或重派原因',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`task_id`, `user_id`),
  CONSTRAINT `ck_task_assignee_1` CHECK (accept_status IN ('PENDING','ACCEPTED','REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='任务人员分派';

CREATE TABLE `task_plan` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `task_id` BIGINT UNSIGNED NOT NULL COMMENT '任务',
  `status` VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '计划状态DRAFT或PUBLISHED',
  `lock_version` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '并发保存版本号，每次保存递增',
  `draft_task_id` BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN status='DRAFT' THEN task_id ELSE NULL END) STORED COMMENT '限制每个任务至多一个草稿',
  `version_no` INT UNSIGNED NOT NULL COMMENT '版本号',
  `area_snapshot` JSON NOT NULL COMMENT '作业区/分区边界与版本及任务执行范围',
  `requirements` JSON NOT NULL COMMENT '照片音频等规则，含无人机起降点、普查区',
  `task_snapshot` JSON NOT NULL COMMENT '发布时人员、目标、起止时间等快照',
  `published_by` BIGINT UNSIGNED NULL COMMENT '发布人',
  `published_at` DATETIME(3) NULL COMMENT '发布时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`task_id`, `version_no`),
  UNIQUE KEY `uq_task_plan_one_draft` (`draft_task_id`),
  CONSTRAINT `ck_task_plan_status` CHECK (status IN ('DRAFT','PUBLISHED')),
  CONSTRAINT `ck_task_plan_publish` CHECK ((status='DRAFT' AND published_by IS NULL AND published_at IS NULL) OR (status='PUBLISHED' AND published_by IS NOT NULL AND published_at IS NOT NULL)),
  CONSTRAINT `ck_task_plan_version` CHECK (version_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='计划草稿与发布版本';

CREATE TABLE `plan_site` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `plan_id` BIGINT UNSIGNED NOT NULL COMMENT '计划版本',
  `code` VARCHAR(40) NOT NULL COMMENT '版本内点位或样线编号',
  `name` VARCHAR(120) NOT NULL COMMENT '名称',
  `site_type` VARCHAR(32) NOT NULL COMMENT '样点或样线；取值 POINT,LINE',
  `order_no` INT UNSIGNED NOT NULL COMMENT '顺序',
  `geometry` JSON NOT NULL COMMENT 'WGS84 Point或LineString',
  `must_visit` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否必到，样线为0',
  `arrival_radius_m` DECIMAL(8,2) NULL COMMENT '允许到达半径30至300米',
  `max_accuracy_m` DECIMAL(8,2) NULL COMMENT '最大定位误差',
  `min_photos` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '最低照片数0至20',
  `min_audio` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '最低音频数',
  `instructions` TEXT NULL COMMENT '现场要求',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`plan_id`, `code`),
  CONSTRAINT `ck_plan_site_1` CHECK (min_photos BETWEEN 0 AND 20),
  CONSTRAINT `ck_plan_site_2` CHECK ((site_type='LINE' AND must_visit=0) OR (site_type='POINT' AND arrival_radius_m BETWEEN 30 AND 300 AND max_accuracy_m > 0)),
  CONSTRAINT `ck_plan_site_3` CHECK (site_type IN ('POINT','LINE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='计划样点与样线';

CREATE TABLE `field_execution` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `task_id` BIGINT UNSIGNED NOT NULL COMMENT '任务',
  `plan_id` BIGINT UNSIGNED NOT NULL COMMENT '固定计划版本',
  `started_by` BIGINT UNSIGNED NOT NULL COMMENT '实际开始人',
  `started_at` DATETIME(3) NOT NULL COMMENT '开始时间',
  `ended_at` DATETIME(3) NULL COMMENT '结束时间',
  `summary` TEXT NULL COMMENT '现场总结',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`task_id`, `plan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='协作执行批次';

CREATE TABLE `position_record` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `execution_id` BIGINT UNSIGNED NOT NULL COMMENT '执行批次',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '实际定位人',
  `raw_longitude` DECIMAL(10,7) NOT NULL COMMENT 'WGS84经度',
  `raw_latitude` DECIMAL(9,7) NOT NULL COMMENT 'WGS84纬度',
  `measured_at` DATETIME(3) NOT NULL COMMENT '设备测量时间',
  `accuracy_m` DECIMAL(10,2) NULL COMMENT '精度米数，可空但不可自动核验',
  `source` VARCHAR(32) NOT NULL COMMENT '来源；取值 GPS,SYSTEM,MAP,MANUAL,TEST',
  `coordinate_system` VARCHAR(16) NOT NULL COMMENT '归一后WGS84',
  `original_payload` JSON NULL COMMENT '设备原始坐标及坐标系',
  `corrected_longitude` DECIMAL(10,7) NULL COMMENT '人工修正经度',
  `corrected_latitude` DECIMAL(9,7) NULL COMMENT '人工修正纬度',
  `correction_reason` TEXT NULL COMMENT '修正原因',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_position_record_1` CHECK (raw_longitude BETWEEN -180 AND 180),
  CONSTRAINT `ck_position_record_2` CHECK (raw_latitude BETWEEN -90 AND 90),
  CONSTRAINT `ck_position_record_3` CHECK (accuracy_m IS NULL OR accuracy_m >= 0),
  CONSTRAINT `ck_position_record_4` CHECK (source IN ('GPS','SYSTEM','MAP','MANUAL','TEST'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='现场定位证据';

CREATE TABLE `arrival_check` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `execution_id` BIGINT UNSIGNED NOT NULL COMMENT '执行批次',
  `site_id` BIGINT UNSIGNED NOT NULL COMMENT '本计划POINT',
  `position_id` BIGINT UNSIGNED NOT NULL COMMENT '定位证据',
  `distance_m` DECIMAL(12,2) NOT NULL COMMENT '到点距离',
  `inside_scope` TINYINT(1) NOT NULL COMMENT '在任务范围内',
  `accuracy_ok` TINYINT(1) NOT NULL COMMENT '精度满足',
  `result` VARCHAR(32) NOT NULL COMMENT '核验结果；取值 PASSED,FAILED',
  `reason` TEXT NOT NULL COMMENT '判定原因',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`execution_id`, `site_id`, `result`),
  CONSTRAINT `ck_arrival_check_1` CHECK (result IN ('PASSED','FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='到达核验证据';

CREATE TABLE `field_exception` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `execution_id` BIGINT UNSIGNED NOT NULL COMMENT '执行批次',
  `site_id` BIGINT UNSIGNED NULL COMMENT '点位，非点位异常可空',
  `position_id` BIGINT UNSIGNED NULL COMMENT '定位证据',
  `applicant_id` BIGINT UNSIGNED NOT NULL COMMENT '申请人',
  `exception_type` VARCHAR(32) NOT NULL COMMENT '补位/越界/跳点/材料不足等',
  `reason` TEXT NOT NULL COMMENT '说明',
  `waive_arrival` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '申请豁免到达',
  `waive_material` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '申请豁免材料',
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '审批状态；取值 PENDING,APPROVED,REJECTED',
  `reviewer_id` BIGINT UNSIGNED NULL COMMENT '审批管理者',
  `review_note` TEXT NULL COMMENT '批准或拒绝依据',
  `reviewed_at` DATETIME(3) NULL COMMENT '审批时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `ix_1` (`execution_id`, `site_id`, `status`),
  CONSTRAINT `ck_field_exception_1` CHECK (status IN ('PENDING','APPROVED','REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='现场例外与批准';

CREATE TABLE `task_submission` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `execution_id` BIGINT UNSIGNED NOT NULL COMMENT '执行批次',
  `submitted_by` BIGINT UNSIGNED NOT NULL COMMENT '提交人',
  `submission_no` INT UNSIGNED NOT NULL COMMENT '提交批次',
  `summary` TEXT NOT NULL COMMENT '现场总结',
  `result_snapshot` JSON NOT NULL COMMENT '当次观察、样本、文件、点位进度、例外的完整快照',
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '提交状态；取值 PENDING,RETURNED,APPROVED',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`execution_id`, `submission_no`),
  CONSTRAINT `ck_task_submission_1` CHECK (status IN ('PENDING','RETURNED','APPROVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='成果提交与不可变快照';

CREATE TABLE `task_acceptance` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `submission_id` BIGINT UNSIGNED NOT NULL COMMENT '被验收批次',
  `reviewer_id` BIGINT UNSIGNED NOT NULL COMMENT '验收人',
  `decision` VARCHAR(32) NOT NULL COMMENT '通过或退回；取值 APPROVE,RETURN',
  `opinion` TEXT NOT NULL COMMENT '验收意见',
  `check_snapshot` JSON NOT NULL COMMENT '当次必到、材料、例外校验结果',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`submission_id`),
  CONSTRAINT `ck_task_acceptance_1` CHECK (decision IN ('APPROVE','RETURN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='成果验收记录';

CREATE TABLE `flight_record` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `execution_id` BIGINT UNSIGNED NOT NULL COMMENT '本次执行与计划',
  `operator_id` BIGINT UNSIGNED NOT NULL COMMENT '实际执行人',
  `flight_no` VARCHAR(48) NOT NULL COMMENT '执行内架次号',
  `started_at` DATETIME(3) NOT NULL COMMENT '开始时间',
  `ended_at` DATETIME(3) NULL COMMENT '结束时间',
  `description` TEXT NOT NULL COMMENT '现场说明',
  `exception_note` TEXT NULL COMMENT '异常说明',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`execution_id`, `flight_no`),
  CONSTRAINT `ck_flight_record_1` CHECK (ended_at IS NULL OR ended_at >= started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='无人机巡查架次';

ALTER TABLE `sys_user_role` ADD CONSTRAINT `fk_sys_user_role_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `sys_user_role` ADD CONSTRAINT `fk_sys_user_role_role_id` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `sys_user_role` ADD CONSTRAINT `fk_sys_user_role_granted_by` FOREIGN KEY (`granted_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `organization` ADD CONSTRAINT `fk_organization_created_by` FOREIGN KEY (`created_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `org_member` ADD CONSTRAINT `fk_org_member_organization_id` FOREIGN KEY (`organization_id`) REFERENCES `organization` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `org_member` ADD CONSTRAINT `fk_org_member_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_profile` ADD CONSTRAINT `fk_expert_profile_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_profile` ADD CONSTRAINT `fk_expert_profile_last_approved_application_id` FOREIGN KEY (`last_approved_application_id`) REFERENCES `expert_application` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_application` ADD CONSTRAINT `fk_expert_application_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_application` ADD CONSTRAINT `fk_expert_application_reviewed_by` FOREIGN KEY (`reviewed_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `notification` ADD CONSTRAINT `fk_notification_recipient_id` FOREIGN KEY (`recipient_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `operation_log` ADD CONSTRAINT `fk_operation_log_actor_id` FOREIGN KEY (`actor_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `business_history` ADD CONSTRAINT `fk_business_history_actor_id` FOREIGN KEY (`actor_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `taxon` ADD CONSTRAINT `fk_taxon_parent_id` FOREIGN KEY (`parent_id`) REFERENCES `taxon` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `species` ADD CONSTRAINT `fk_species_taxon_id` FOREIGN KEY (`taxon_id`) REFERENCES `taxon` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `species` ADD CONSTRAINT `fk_species_maintainer_id` FOREIGN KEY (`maintainer_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `article` ADD CONSTRAINT `fk_article_author_id` FOREIGN KEY (`author_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `knowledge_entity` ADD CONSTRAINT `fk_knowledge_entity_species_id` FOREIGN KEY (`species_id`) REFERENCES `species` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `knowledge_entity` ADD CONSTRAINT `fk_knowledge_entity_observation_id` FOREIGN KEY (`observation_id`) REFERENCES `observation` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `knowledge_entity` ADD CONSTRAINT `fk_knowledge_entity_article_id` FOREIGN KEY (`article_id`) REFERENCES `article` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `knowledge_relation` ADD CONSTRAINT `fk_knowledge_relation_subject_id` FOREIGN KEY (`subject_id`) REFERENCES `knowledge_entity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `knowledge_relation` ADD CONSTRAINT `fk_knowledge_relation_object_id` FOREIGN KEY (`object_id`) REFERENCES `knowledge_entity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `favorite` ADD CONSTRAINT `fk_favorite_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `favorite` ADD CONSTRAINT `fk_favorite_species_id` FOREIGN KEY (`species_id`) REFERENCES `species` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `chat_session` ADD CONSTRAINT `fk_chat_session_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `chat_message` ADD CONSTRAINT `fk_chat_message_session_id` FOREIGN KEY (`session_id`) REFERENCES `chat_session` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `answer_reference` ADD CONSTRAINT `fk_answer_reference_message_id` FOREIGN KEY (`message_id`) REFERENCES `chat_message` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `answer_reference` ADD CONSTRAINT `fk_answer_reference_entity_id` FOREIGN KEY (`entity_id`) REFERENCES `knowledge_entity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `file_record` ADD CONSTRAINT `fk_file_record_uploaded_by` FOREIGN KEY (`uploaded_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `file_relation` ADD CONSTRAINT `fk_file_relation_file_id` FOREIGN KEY (`file_id`) REFERENCES `file_record` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `species_sample` ADD CONSTRAINT `fk_species_sample_file_id` FOREIGN KEY (`file_id`) REFERENCES `file_record` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `species_sample` ADD CONSTRAINT `fk_species_sample_species_id` FOREIGN KEY (`species_id`) REFERENCES `species` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `species_sample` ADD CONSTRAINT `fk_species_sample_source_observation_id` FOREIGN KEY (`source_observation_id`) REFERENCES `observation` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `species_sample` ADD CONSTRAINT `fk_species_sample_organization_id` FOREIGN KEY (`organization_id`) REFERENCES `organization` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `species_sample` ADD CONSTRAINT `fk_species_sample_work_area_id` FOREIGN KEY (`work_area_id`) REFERENCES `work_area` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `species_sample` ADD CONSTRAINT `fk_species_sample_created_by` FOREIGN KEY (`created_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation` ADD CONSTRAINT `fk_observation_recorder_id` FOREIGN KEY (`recorder_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation` ADD CONSTRAINT `fk_observation_organization_id` FOREIGN KEY (`organization_id`) REFERENCES `organization` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation` ADD CONSTRAINT `fk_observation_species_id` FOREIGN KEY (`species_id`) REFERENCES `species` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation` ADD CONSTRAINT `fk_observation_work_area_id` FOREIGN KEY (`work_area_id`) REFERENCES `work_area` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation` ADD CONSTRAINT `fk_observation_execution_id` FOREIGN KEY (`execution_id`) REFERENCES `field_execution` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation` ADD CONSTRAINT `fk_observation_site_id` FOREIGN KEY (`site_id`) REFERENCES `plan_site` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation` ADD CONSTRAINT `fk_observation_flight_id` FOREIGN KEY (`flight_id`) REFERENCES `flight_record` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation` ADD CONSTRAINT `fk_observation_identify_task_id` FOREIGN KEY (`identify_task_id`) REFERENCES `identify_task` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation_sample` ADD CONSTRAINT `fk_observation_sample_observation_id` FOREIGN KEY (`observation_id`) REFERENCES `observation` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `observation_sample` ADD CONSTRAINT `fk_observation_sample_sample_id` FOREIGN KEY (`sample_id`) REFERENCES `species_sample` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `identify_task` ADD CONSTRAINT `fk_identify_task_submitted_by` FOREIGN KEY (`submitted_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `identify_task` ADD CONSTRAINT `fk_identify_task_file_id` FOREIGN KEY (`file_id`) REFERENCES `file_record` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `identify_result` ADD CONSTRAINT `fk_identify_result_task_id` FOREIGN KEY (`task_id`) REFERENCES `identify_task` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `identify_result` ADD CONSTRAINT `fk_identify_result_species_id` FOREIGN KEY (`species_id`) REFERENCES `species` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `post` ADD CONSTRAINT `fk_post_author_id` FOREIGN KEY (`author_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `post` ADD CONSTRAINT `fk_post_observation_id` FOREIGN KEY (`observation_id`) REFERENCES `observation` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `post` ADD CONSTRAINT `fk_post_published_revision_id` FOREIGN KEY (`published_revision_id`) REFERENCES `post_revision` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `post_revision` ADD CONSTRAINT `fk_post_revision_post_id` FOREIGN KEY (`post_id`) REFERENCES `post` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `comment` ADD CONSTRAINT `fk_comment_post_id` FOREIGN KEY (`post_id`) REFERENCES `post` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `comment` ADD CONSTRAINT `fk_comment_author_id` FOREIGN KEY (`author_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `post_like` ADD CONSTRAINT `fk_post_like_post_id` FOREIGN KEY (`post_id`) REFERENCES `post` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `post_like` ADD CONSTRAINT `fk_post_like_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `report` ADD CONSTRAINT `fk_report_reporter_id` FOREIGN KEY (`reporter_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `report` ADD CONSTRAINT `fk_report_post_id` FOREIGN KEY (`post_id`) REFERENCES `post` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `report` ADD CONSTRAINT `fk_report_comment_id` FOREIGN KEY (`comment_id`) REFERENCES `comment` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `report` ADD CONSTRAINT `fk_report_handled_by` FOREIGN KEY (`handled_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `content_review` ADD CONSTRAINT `fk_content_review_reviewer_id` FOREIGN KEY (`reviewer_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_question` ADD CONSTRAINT `fk_expert_question_asker_id` FOREIGN KEY (`asker_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_question` ADD CONSTRAINT `fk_expert_question_assigned_expert_id` FOREIGN KEY (`assigned_expert_id`) REFERENCES `expert_profile` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_question` ADD CONSTRAINT `fk_expert_question_source_identify_id` FOREIGN KEY (`source_identify_id`) REFERENCES `identify_task` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_question` ADD CONSTRAINT `fk_expert_question_source_observation_id` FOREIGN KEY (`source_observation_id`) REFERENCES `observation` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_question` ADD CONSTRAINT `fk_expert_question_source_message_id` FOREIGN KEY (`source_message_id`) REFERENCES `chat_message` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_message` ADD CONSTRAINT `fk_expert_message_question_id` FOREIGN KEY (`question_id`) REFERENCES `expert_question` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `expert_message` ADD CONSTRAINT `fk_expert_message_author_id` FOREIGN KEY (`author_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `verification` ADD CONSTRAINT `fk_verification_expert_user_id` FOREIGN KEY (`expert_user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `verification` ADD CONSTRAINT `fk_verification_question_id` FOREIGN KEY (`question_id`) REFERENCES `expert_question` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `verification` ADD CONSTRAINT `fk_verification_observation_id` FOREIGN KEY (`observation_id`) REFERENCES `observation` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `verification` ADD CONSTRAINT `fk_verification_identify_task_id` FOREIGN KEY (`identify_task_id`) REFERENCES `identify_task` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `verification` ADD CONSTRAINT `fk_verification_concluded_species_id` FOREIGN KEY (`concluded_species_id`) REFERENCES `species` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `project` ADD CONSTRAINT `fk_project_organization_id` FOREIGN KEY (`organization_id`) REFERENCES `organization` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `project` ADD CONSTRAINT `fk_project_manager_id` FOREIGN KEY (`manager_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `project_member` ADD CONSTRAINT `fk_project_member_project_id` FOREIGN KEY (`project_id`) REFERENCES `project` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `project_member` ADD CONSTRAINT `fk_project_member_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `work_area` ADD CONSTRAINT `fk_work_area_organization_id` FOREIGN KEY (`organization_id`) REFERENCES `organization` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `work_area` ADD CONSTRAINT `fk_work_area_manager_id` FOREIGN KEY (`manager_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;
ALTER TABLE `work_area_boundary_version` ADD CONSTRAINT `fk_work_area_boundary_version_area_id` FOREIGN KEY (`work_area_id`) REFERENCES `work_area` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;
ALTER TABLE `work_area_boundary_version` ADD CONSTRAINT `fk_work_area_boundary_version_created_by` FOREIGN KEY (`created_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `project_work_area` ADD CONSTRAINT `fk_project_work_area_project_id` FOREIGN KEY (`project_id`) REFERENCES `project` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `project_work_area` ADD CONSTRAINT `fk_project_work_area_work_area_id` FOREIGN KEY (`work_area_id`) REFERENCES `work_area` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `subarea` ADD CONSTRAINT `fk_subarea_work_area_id` FOREIGN KEY (`work_area_id`) REFERENCES `work_area` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `subarea` ADD CONSTRAINT `fk_subarea_manager_id` FOREIGN KEY (`manager_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_task` ADD CONSTRAINT `fk_field_task_project_id` FOREIGN KEY (`project_id`) REFERENCES `project` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_task` ADD CONSTRAINT `fk_field_task_work_area_id` FOREIGN KEY (`work_area_id`) REFERENCES `work_area` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_task` ADD CONSTRAINT `fk_field_task_subarea_id` FOREIGN KEY (`subarea_id`) REFERENCES `subarea` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_task` ADD CONSTRAINT `fk_field_task_leader_id` FOREIGN KEY (`leader_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_task` ADD CONSTRAINT `fk_field_task_target_species_id` FOREIGN KEY (`target_species_id`) REFERENCES `species` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_task` ADD CONSTRAINT `fk_field_task_current_plan_id` FOREIGN KEY (`current_plan_id`) REFERENCES `task_plan` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `task_assignee` ADD CONSTRAINT `fk_task_assignee_task_id` FOREIGN KEY (`task_id`) REFERENCES `field_task` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `task_assignee` ADD CONSTRAINT `fk_task_assignee_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `task_plan` ADD CONSTRAINT `fk_task_plan_task_id` FOREIGN KEY (`task_id`) REFERENCES `field_task` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `task_plan` ADD CONSTRAINT `fk_task_plan_published_by` FOREIGN KEY (`published_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `plan_site` ADD CONSTRAINT `fk_plan_site_plan_id` FOREIGN KEY (`plan_id`) REFERENCES `task_plan` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_execution` ADD CONSTRAINT `fk_field_execution_task_id` FOREIGN KEY (`task_id`) REFERENCES `field_task` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_execution` ADD CONSTRAINT `fk_field_execution_plan_id` FOREIGN KEY (`plan_id`) REFERENCES `task_plan` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_execution` ADD CONSTRAINT `fk_field_execution_started_by` FOREIGN KEY (`started_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `position_record` ADD CONSTRAINT `fk_position_record_execution_id` FOREIGN KEY (`execution_id`) REFERENCES `field_execution` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `position_record` ADD CONSTRAINT `fk_position_record_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `arrival_check` ADD CONSTRAINT `fk_arrival_check_execution_id` FOREIGN KEY (`execution_id`) REFERENCES `field_execution` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `arrival_check` ADD CONSTRAINT `fk_arrival_check_site_id` FOREIGN KEY (`site_id`) REFERENCES `plan_site` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `arrival_check` ADD CONSTRAINT `fk_arrival_check_position_id` FOREIGN KEY (`position_id`) REFERENCES `position_record` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_exception` ADD CONSTRAINT `fk_field_exception_execution_id` FOREIGN KEY (`execution_id`) REFERENCES `field_execution` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_exception` ADD CONSTRAINT `fk_field_exception_site_id` FOREIGN KEY (`site_id`) REFERENCES `plan_site` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_exception` ADD CONSTRAINT `fk_field_exception_position_id` FOREIGN KEY (`position_id`) REFERENCES `position_record` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_exception` ADD CONSTRAINT `fk_field_exception_applicant_id` FOREIGN KEY (`applicant_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `field_exception` ADD CONSTRAINT `fk_field_exception_reviewer_id` FOREIGN KEY (`reviewer_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `task_submission` ADD CONSTRAINT `fk_task_submission_execution_id` FOREIGN KEY (`execution_id`) REFERENCES `field_execution` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `task_submission` ADD CONSTRAINT `fk_task_submission_submitted_by` FOREIGN KEY (`submitted_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `task_acceptance` ADD CONSTRAINT `fk_task_acceptance_submission_id` FOREIGN KEY (`submission_id`) REFERENCES `task_submission` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `task_acceptance` ADD CONSTRAINT `fk_task_acceptance_reviewer_id` FOREIGN KEY (`reviewer_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `flight_record` ADD CONSTRAINT `fk_flight_record_execution_id` FOREIGN KEY (`execution_id`) REFERENCES `field_execution` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE `flight_record` ADD CONSTRAINT `fk_flight_record_operator_id` FOREIGN KEY (`operator_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;
