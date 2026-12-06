-- 成员4（community）增量迁移：为已初始化数据库补充「SimHash 相似检测 + 敏感词过滤」所需结构。
-- 适用：已执行过 01_基础表.sql 的老库；全新库直接使用 01_基础表.sql 即可（本文件幂等可重复执行）。
-- 1) post 表补 simhash 列（MySQL 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 守卫）
SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'post' AND COLUMN_NAME = 'simhash');
SET @ddl = IF(@col_exists = 0,
              'ALTER TABLE `post` ADD COLUMN `simhash` BIGINT NULL COMMENT ''正文SimHash指纹（64位有符号，相似检测用）'' AFTER `published_revision_id`',
              'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2) 敏感词库表（幂等）
CREATE TABLE IF NOT EXISTS `sensitive_word` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
  `word` VARCHAR(64) NOT NULL COMMENT '敏感词',
  `level` VARCHAR(16) NOT NULL DEFAULT 'REVIEW' COMMENT '处置等级；取值 BLOCK,REVIEW',
  `category` VARCHAR(32) NULL COMMENT '分类（可选）',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_1` (`word`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='敏感词库（成员4扩展）';
