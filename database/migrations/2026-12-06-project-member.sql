-- 为调查项目建立成员关系。可在既有数据库中重复执行。
CREATE TABLE IF NOT EXISTS `project_member` (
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
  CONSTRAINT `ck_project_member_status` CHECK (status IN ('ACTIVE','DISABLED')),
  CONSTRAINT `fk_project_member_project_id` FOREIGN KEY (`project_id`) REFERENCES `project` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_project_member_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='调查项目参与成员';
