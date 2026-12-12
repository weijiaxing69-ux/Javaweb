-- 专家问题：记录关闭人，并支持“申请重新打开 / 申请公开”。
-- closed_by 为空的历史数据视为管理员关闭，普通参与者只能申请重开，不能直接解开。
ALTER TABLE `expert_question`
  ADD COLUMN `closed_by` BIGINT UNSIGNED NULL COMMENT '关闭人；为空表示历史数据' AFTER `is_public`,
  ADD COLUMN `reopen_requested` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否有人申请重新打开' AFTER `closed_by`,
  ADD COLUMN `reopen_note` VARCHAR(1000) NULL COMMENT '重开申请原因' AFTER `reopen_requested`,
  ADD COLUMN `public_requested` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否申请公开' AFTER `reopen_note`,
  ADD COLUMN `public_note` VARCHAR(1000) NULL COMMENT '公开申请原因' AFTER `public_requested`;
