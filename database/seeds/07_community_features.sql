-- 成员4（community）内容治理扩展种子：敏感词库（幂等）。
-- 说明：BLOCK 级命中直接拒绝内容；REVIEW 级命中仅提示（不拦截），避免误伤正常讨论。
-- 依赖：01_基础表.sql（或 001_community_simhash_sensitive_word.sql）已建立 sensitive_word 表。
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO sensitive_word(word, level, category, enabled) VALUES
('赌博','BLOCK','违法',1),
('毒品','BLOCK','违法',1),
('诈骗','BLOCK','违法',1),
('色情','BLOCK','低俗',1),
('卖淫','BLOCK','低俗',1),
('裸聊','BLOCK','低俗',1),
('枪支弹药','BLOCK','违法',1),
('代开发票','BLOCK','违法',1),
('假币','BLOCK','违法',1),
('传销','BLOCK','违法',1),
('加我微信','REVIEW','引流',1),
('微信号','REVIEW','引流',1),
('二维码','REVIEW','引流',1),
('兼职刷单','REVIEW','广告',1),
('免费领取','REVIEW','广告',1)
ON DUPLICATE KEY UPDATE level=VALUES(level), category=VALUES(category), enabled=VALUES(enabled);

COMMIT;
