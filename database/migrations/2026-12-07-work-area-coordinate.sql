-- 作业区空间建档、不可变边界版本和明确的坐标系/来源。
-- 可重复执行；历史区域的来源按迁移默认值 MANUAL 记录，不伪装成设备 GPS。
DELIMITER $$
CREATE PROCEDURE `migrate_work_area_coordinate_fields`()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area' AND COLUMN_NAME='key_species') THEN
    ALTER TABLE `work_area` ADD COLUMN `key_species` TEXT NULL COMMENT '重点动植物' AFTER `habitat`;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area' AND COLUMN_NAME='center_source') THEN
    ALTER TABLE `work_area` ADD COLUMN `center_source` VARCHAR(32) NOT NULL DEFAULT 'MANUAL' COMMENT '中心点来源；GPS,SYSTEM,MAP,MANUAL,TEST' AFTER `center_latitude`;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area' AND COLUMN_NAME='center_measured_at') THEN
    ALTER TABLE `work_area` ADD COLUMN `center_measured_at` DATETIME(3) NULL COMMENT '中心点设备测量时间' AFTER `center_latitude`;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area' AND COLUMN_NAME='center_accuracy_m') THEN
    ALTER TABLE `work_area` ADD COLUMN `center_accuracy_m` DECIMAL(10,2) NULL COMMENT '中心点定位精度米数' AFTER `center_measured_at`;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area' AND COLUMN_NAME='center_source_reason') THEN
    ALTER TABLE `work_area` ADD COLUMN `center_source_reason` VARCHAR(1000) NULL COMMENT '地图、手工或模拟来源说明' AFTER `center_accuracy_m`;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area' AND COLUMN_NAME='boundary_shape') THEN
    ALTER TABLE `work_area` ADD COLUMN `boundary_shape` VARCHAR(16) NOT NULL DEFAULT 'POLYGON' COMMENT '边界形状；RECTANGLE,CIRCLE,POLYGON' AFTER `center_source`;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area' AND COLUMN_NAME='boundary_radius_m') THEN
    ALTER TABLE `work_area` ADD COLUMN `boundary_radius_m` DECIMAL(12,2) NULL COMMENT '圆形边界半径（米）' AFTER `boundary_shape`;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='observation' AND COLUMN_NAME='coordinate_system') THEN
    ALTER TABLE `observation` ADD COLUMN `coordinate_system` VARCHAR(16) NOT NULL DEFAULT 'WGS84' COMMENT '入库统一坐标系' AFTER `location_source`;
  END IF;
END$$
DELIMITER ;
CALL `migrate_work_area_coordinate_fields`();
DROP PROCEDURE `migrate_work_area_coordinate_fields`;

CREATE TABLE IF NOT EXISTS `work_area_boundary_version` (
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

DELIMITER $$
CREATE PROCEDURE `migrate_work_area_boundary_source_reason`()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area_boundary_version' AND COLUMN_NAME='source_reason') THEN
    ALTER TABLE `work_area_boundary_version` ADD COLUMN `source_reason` VARCHAR(1000) NULL COMMENT '地图、手工或模拟来源说明' AFTER `accuracy_m`;
  END IF;
END$$
DELIMITER ;
CALL `migrate_work_area_boundary_source_reason`();
DROP PROCEDURE `migrate_work_area_boundary_source_reason`;

DELIMITER $$
CREATE PROCEDURE `migrate_work_area_boundary_foreign_keys`()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area_boundary_version' AND CONSTRAINT_NAME='fk_work_area_boundary_version_area_id') THEN
    ALTER TABLE `work_area_boundary_version` ADD CONSTRAINT `fk_work_area_boundary_version_area_id`
      FOREIGN KEY (`work_area_id`) REFERENCES `work_area` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_area_boundary_version' AND CONSTRAINT_NAME='fk_work_area_boundary_version_created_by') THEN
    ALTER TABLE `work_area_boundary_version` ADD CONSTRAINT `fk_work_area_boundary_version_created_by`
      FOREIGN KEY (`created_by`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT;
  END IF;
END$$
DELIMITER ;
CALL `migrate_work_area_boundary_foreign_keys`();
DROP PROCEDURE `migrate_work_area_boundary_foreign_keys`;

INSERT INTO `work_area_boundary_version`
  (`work_area_id`,`version_no`,`center_longitude`,`center_latitude`,`measured_at`,`accuracy_m`,`source_reason`,`source`,`coordinate_system`,
   `shape_type`,`radius_m`,`boundary`,`created_by`)
SELECT wa.id,wa.boundary_version,wa.center_longitude,wa.center_latitude,wa.center_measured_at,wa.center_accuracy_m,wa.center_source_reason,wa.center_source,'WGS84',
       wa.boundary_shape,wa.boundary_radius_m,wa.boundary,wa.manager_id
FROM work_area wa
WHERE wa.deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM work_area_boundary_version v
                  WHERE v.work_area_id=wa.id AND v.version_no=wa.boundary_version);
