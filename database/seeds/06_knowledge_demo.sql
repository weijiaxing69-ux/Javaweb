-- 成员2知识模块演示数据：8个真实物种、分类树、科普文章与知识关系。
-- 物种图片位于 backend/src/main/resources/static/species-images/，来源与许可见 sources.json。
-- 仅用于课程演示；请在空知识库上执行一次，重复执行会因学名唯一约束而整体回滚。
SET NAMES utf8mb4;
START TRANSACTION;

SET @tax_source='《中国生物物种名录》2024版（教学整理）';
SET @species_source='《中国生物物种名录》2024版、IUCN Red List、《中国植物志》（教学整理）';
SET @maintainer=(SELECT u.id FROM sys_user u
  JOIN sys_user_role ur ON ur.user_id=u.id
  JOIN sys_role r ON r.id=ur.role_id
  WHERE r.role_code IN ('SUPER_ADMIN','SYSTEM_ADMIN') AND u.status='ACTIVE'
  ORDER BY u.id LIMIT 1);
SET @maintainer=COALESCE(@maintainer,(SELECT id FROM sys_user WHERE status='ACTIVE' ORDER BY id LIMIT 1));

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (NULL,'动物界','Animalia','KINGDOM',@tax_source,1);
SET @animal=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@animal,'脊索动物门','Chordata','PHYLUM',@tax_source,1);
SET @chordata=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@chordata,'哺乳纲','Mammalia','CLASS',@tax_source,1);
SET @mammalia=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@mammalia,'食肉目','Carnivora','ORDER',@tax_source,1);
SET @carnivora=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@carnivora,'熊科','Ursidae','FAMILY',@tax_source,1),
  (@carnivora,'猫科','Felidae','FAMILY',@tax_source,2);
SET @ursidae=(SELECT id FROM taxon WHERE parent_id=@carnivora AND scientific_name='Ursidae');
SET @felidae=(SELECT id FROM taxon WHERE parent_id=@carnivora AND scientific_name='Felidae');
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@ursidae,'大熊猫属','Ailuropoda','GENUS',@tax_source,1);
SET @ailuropoda=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@ailuropoda,'大熊猫','Ailuropoda melanoleuca','SPECIES',@tax_source,1);
SET @tax_panda=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@felidae,'豹属','Panthera','GENUS',@tax_source,1);
SET @panthera=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@panthera,'雪豹','Panthera uncia','SPECIES',@tax_source,1);
SET @tax_snow=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@mammalia,'灵长目','Primates','ORDER',@tax_source,2);
SET @primates=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@primates,'猴科','Cercopithecidae','FAMILY',@tax_source,1);
SET @cercopithecidae=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@cercopithecidae,'仰鼻猴属','Rhinopithecus','GENUS',@tax_source,1);
SET @rhinopithecus=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@rhinopithecus,'川金丝猴','Rhinopithecus roxellana','SPECIES',@tax_source,1);
SET @tax_monkey=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@chordata,'鸟纲','Aves','CLASS',@tax_source,2);
SET @aves=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@aves,'鹈形目','Pelecaniformes','ORDER',@tax_source,1),
  (@aves,'鹤形目','Gruiformes','ORDER',@tax_source,2);
SET @pelecaniformes=(SELECT id FROM taxon WHERE parent_id=@aves AND scientific_name='Pelecaniformes');
SET @gruiformes=(SELECT id FROM taxon WHERE parent_id=@aves AND scientific_name='Gruiformes');
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@pelecaniformes,'鹮科','Threskiornithidae','FAMILY',@tax_source,1);
SET @threskiornithidae=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@threskiornithidae,'朱鹮属','Nipponia','GENUS',@tax_source,1);
SET @nipponia=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@nipponia,'朱鹮','Nipponia nippon','SPECIES',@tax_source,1);
SET @tax_ibis=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@gruiformes,'鹤科','Gruidae','FAMILY',@tax_source,1);
SET @gruidae=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@gruidae,'鹤属','Grus','GENUS',@tax_source,1);
SET @grus=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@grus,'丹顶鹤','Grus japonensis','SPECIES',@tax_source,1);
SET @tax_crane=LAST_INSERT_ID();

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (NULL,'植物界','Plantae','KINGDOM',@tax_source,2);
SET @plantae=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@plantae,'裸子植物门','Pinophyta','PHYLUM',@tax_source,1),
  (@plantae,'被子植物门','Magnoliophyta','PHYLUM',@tax_source,2);
SET @pinophyta=(SELECT id FROM taxon WHERE parent_id=@plantae AND scientific_name='Pinophyta');
SET @magnoliophyta=(SELECT id FROM taxon WHERE parent_id=@plantae AND scientific_name='Magnoliophyta');
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@pinophyta,'银杏纲','Ginkgoopsida','CLASS',@tax_source,1),
  (@pinophyta,'松柏纲','Pinopsida','CLASS',@tax_source,2);
SET @ginkgoopsida=(SELECT id FROM taxon WHERE parent_id=@pinophyta AND scientific_name='Ginkgoopsida');
SET @pinopsida=(SELECT id FROM taxon WHERE parent_id=@pinophyta AND scientific_name='Pinopsida');
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@ginkgoopsida,'银杏目','Ginkgoales','ORDER',@tax_source,1),
  (@pinopsida,'松柏目','Pinales','ORDER',@tax_source,1);
SET @ginkgoales=(SELECT id FROM taxon WHERE parent_id=@ginkgoopsida AND scientific_name='Ginkgoales');
SET @pinales=(SELECT id FROM taxon WHERE parent_id=@pinopsida AND scientific_name='Pinales');
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@ginkgoales,'银杏科','Ginkgoaceae','FAMILY',@tax_source,1),
  (@pinales,'红豆杉科','Taxaceae','FAMILY',@tax_source,1);
SET @ginkgoaceae=(SELECT id FROM taxon WHERE parent_id=@ginkgoales AND scientific_name='Ginkgoaceae');
SET @taxaceae=(SELECT id FROM taxon WHERE parent_id=@pinales AND scientific_name='Taxaceae');
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@ginkgoaceae,'银杏属','Ginkgo','GENUS',@tax_source,1),
  (@taxaceae,'红豆杉属','Taxus','GENUS',@tax_source,1);
SET @ginkgo=(SELECT id FROM taxon WHERE parent_id=@ginkgoaceae AND scientific_name='Ginkgo');
SET @taxus=(SELECT id FROM taxon WHERE parent_id=@taxaceae AND scientific_name='Taxus');
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@ginkgo,'银杏','Ginkgo biloba','SPECIES',@tax_source,1);
SET @tax_ginkgo=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@taxus,'红豆杉','Taxus chinensis','SPECIES',@tax_source,1);
SET @tax_yew=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@magnoliophyta,'双子叶植物纲','Magnoliopsida','CLASS',@tax_source,1);
SET @magnoliopsida=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@magnoliopsida,'山茱萸目','Cornales','ORDER',@tax_source,1);
SET @cornales=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@cornales,'蓝果树科','Nyssaceae','FAMILY',@tax_source,1);
SET @nyssaceae=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@nyssaceae,'珙桐属','Davidia','GENUS',@tax_source,1);
SET @davidia=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@davidia,'珙桐','Davidia involucrata','SPECIES',@tax_source,1);
SET @tax_dove=LAST_INSERT_ID();

INSERT INTO species(taxon_id,name_zh,scientific_name,category,habitat,morphology,introduction,source,protection_level,review_status,maintainer_id) VALUES
(@tax_panda,'大熊猫','Ailuropoda melanoleuca','ANIMAL',
 '四川、陕西、甘肃海拔1200至3400米的竹林。',
 '体型肥硕，黑白毛色，黑眼圈明显，以竹类为主食。',
 '中国特有珍稀兽类，经过长期保护，野外种群逐步恢复，是生物多样性保护的旗舰物种。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_ibis,'朱鹮','Nipponia nippon','ANIMAL',
 '陕西洋县等地的湿地、稻田与浅水溪流。',
 '体羽白色，繁殖期头颈部呈灰黑色，脸裸露呈红色，喙长而下弯。',
 '曾一度被认为野外灭绝，1981年在陕西洋县重新发现7只野生个体，经就地保护和人工繁育，种群逐步恢复。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_crane,'丹顶鹤','Grus japonensis','ANIMAL',
 '东北沼泽湿地繁殖，长江下游及沿海滩涂越冬。',
 '体羽白色，头顶裸露皮肤呈鲜红色，颈长腿长。',
 '大型涉禽，对湿地环境变化敏感，被列为国家一级重点保护野生动物。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_snow,'雪豹','Panthera uncia','ANIMAL',
 '青藏高原及周边海拔2500至5000米的高山裸岩与草甸。',
 '灰白色毛皮具黑色环斑，尾粗长，适应高寒山地环境。',
 '高山生态系统旗舰物种，行踪隐秘，是评估高海拔生态质量的重要指示物种。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_monkey,'川金丝猴','Rhinopithecus roxellana','ANIMAL',
 '四川、陕西、甘肃等地海拔1500至3400米的针阔混交林。',
 '面部蓝色，吻部短，背部金黄色长毛，尾长。',
 '中国特有灵长类，营群居生活，以植物嫩叶、果实和树皮为食。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_ginkgo,'银杏','Ginkgo biloba','PLANT',
 '浙江天目山等地残存野生种群，南北各地广泛栽培。',
 '落叶乔木，叶片扇形，种子外种皮肉质，秋季叶色金黄。',
 '现存最古老的裸子植物之一，被称为“活化石”，野生种群受到重点保护。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_dove,'珙桐','Davidia involucrata','PLANT',
 '湖北、湖南、四川、贵州、云南等地山地常绿阔叶林。',
 '落叶乔木，花序基部有两枚大型白色苞片，形似白鸽展翅。',
 '中国特有珍稀植物，因白色苞片似鸽子展翅，被称为“中国鸽子树”。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_yew,'红豆杉','Taxus chinensis','PLANT',
 '中国南方山地常绿阔叶林及针阔混交林。',
 '常绿乔木或灌木，叶条形，种子外有红色肉质假种皮。',
 '古老孑遗植物，树皮和枝叶含紫杉醇，野生资源受到严格保护。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer);

INSERT INTO article(author_id,title,body,source,status) VALUES
(@maintainer,'大熊猫：从“濒危”到“易危”的保护之路',
 '大熊猫是中国特有的珍稀兽类，主要分布在四川、陕西和甘肃的竹林生境。它们以竹类为主食，食性高度特化，因此竹林质量直接关系到种群生存。\n\n近年来，随着天然林保护、栖息地修复和巡护监测的推进，大熊猫野外种群数量逐步恢复。2021年，大熊猫受威胁等级由“濒危”调整为“易危”，但栖息地破碎化仍是长期挑战。',
 '世界自然保护联盟（IUCN）红色名录、国家林业和草原局公开资料（教学整理）','PUBLISHED'),
(@maintainer,'朱鹮的野外重生',
 '朱鹮曾广泛分布于东亚，20世纪中期以后野外种群急剧下降。1981年，科研人员在陕西洋县重新发现7只野生朱鹮，随后通过就地保护、人工繁育和野化放归，逐步建立起多个种群。\n\n朱鹮对湿地和稻田环境十分敏感，保护朱鹮不仅是保护一个物种，也是在维护人与湿地共生的生态系统。',
 '陕西汉中朱鹮国家级自然保护区公开资料（教学整理）','PUBLISHED'),
(@maintainer,'珙桐：山林里的“中国鸽子树”',
 '珙桐是中国特有的珍稀落叶乔木，花序基部的大型白色苞片让它获得“中国鸽子树”的美称。它通常生长在湿润的山地常绿阔叶林中，对生境变化较为敏感。\n\n保护珙桐需要保留完整的山地森林结构，减少人为干扰。通过就地保护、种质资源保存和科普宣传，可以让更多人认识这一古老的植物。',
 '《中国植物志》、中国科学院植物研究所公开资料（教学整理）','PUBLISHED');

INSERT INTO knowledge_entity(entity_type,name,description,source,species_id)
SELECT 'SPECIES',name_zh,CONCAT('物种档案：',introduction),@species_source,id
FROM species WHERE scientific_name IN ('Ailuropoda melanoleuca','Nipponia nippon','Grus japonensis','Panthera uncia','Rhinopithecus roxellana','Ginkgo biloba','Davidia involucrata','Taxus chinensis');

INSERT INTO knowledge_entity(entity_type,name,description,source) VALUES
('HABITAT','高山竹林','大熊猫活动的高海拔竹林生境。',@species_source),
('HABITAT','山地湿地','朱鹮与丹顶鹤利用的湿地、稻田和浅水环境。',@species_source),
('HABITAT','高寒山地','雪豹活动的裸岩、草甸与高山峡谷。',@species_source),
('HABITAT','亚高山针阔混交林','川金丝猴栖息的针阔混交林。',@species_source),
('HABITAT','山地常绿阔叶林','珙桐等珍稀植物生长的湿润山地森林。',@species_source),
('FOOD','竹类','大熊猫的主要食物。',@species_source),
('FOOD','小鱼与水生昆虫','朱鹮等涉禽的食物来源。',@species_source),
('FOOD','植物嫩叶与果实','川金丝猴的重要食物。',@species_source);

INSERT INTO knowledge_relation(subject_id,predicate,object_id,source,review_status)
SELECT s.id,'栖息于',o.id,@species_source,'APPROVED'
FROM knowledge_entity s JOIN knowledge_entity o ON o.entity_type='HABITAT'
WHERE s.entity_type='SPECIES' AND (
  (s.name='大熊猫' AND o.name='高山竹林') OR
  (s.name='朱鹮' AND o.name='山地湿地') OR
  (s.name='丹顶鹤' AND o.name='山地湿地') OR
  (s.name='雪豹' AND o.name='高寒山地') OR
  (s.name='川金丝猴' AND o.name='亚高山针阔混交林') OR
  (s.name='珙桐' AND o.name='山地常绿阔叶林')
);
INSERT INTO knowledge_relation(subject_id,predicate,object_id,source,review_status)
SELECT s.id,'取食',o.id,@species_source,'APPROVED'
FROM knowledge_entity s JOIN knowledge_entity o ON o.entity_type='FOOD'
WHERE s.entity_type='SPECIES' AND (
  (s.name='大熊猫' AND o.name='竹类') OR
  (s.name='朱鹮' AND o.name='小鱼与水生昆虫') OR
  (s.name='川金丝猴' AND o.name='植物嫩叶与果实')
);

COMMIT;
