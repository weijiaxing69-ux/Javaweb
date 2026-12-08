-- 成员2知识模块演示数据：30个真实物种、分类树、科普文章、知识关系与20组问答样例。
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

-- ---------- 扩充分类节点：最终演示 30 个物种 ----------
-- 哺乳纲：偶蹄目、奇蹄目、鲸目、鳞甲目，以及已有科下的新属/种。
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@mammalia,'偶蹄目','Artiodactyla','ORDER',@tax_source,3),
  (@mammalia,'奇蹄目','Perissodactyla','ORDER',@tax_source,4),
  (@mammalia,'鲸目','Cetacea','ORDER',@tax_source,5),
  (@mammalia,'鳞甲目','Pholidota','ORDER',@tax_source,6);
SET @artiodactyla=(SELECT id FROM taxon WHERE parent_id=@mammalia AND scientific_name='Artiodactyla');
SET @perissodactyla=(SELECT id FROM taxon WHERE parent_id=@mammalia AND scientific_name='Perissodactyla');
SET @cetacea=(SELECT id FROM taxon WHERE parent_id=@mammalia AND scientific_name='Cetacea');
SET @pholidota=(SELECT id FROM taxon WHERE parent_id=@mammalia AND scientific_name='Pholidota');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@ursidae,'熊属','Ursus','GENUS',@tax_source,2),
  (@artiodactyla,'牛科','Bovidae','FAMILY',@tax_source,1),
  (@artiodactyla,'鹿科','Cervidae','FAMILY',@tax_source,2),
  (@perissodactyla,'马科','Equidae','FAMILY',@tax_source,1),
  (@cetacea,'鼠海豚科','Phocoenidae','FAMILY',@tax_source,1),
  (@pholidota,'穿山甲科','Manidae','FAMILY',@tax_source,1);
SET @ursus=(SELECT id FROM taxon WHERE parent_id=@ursidae AND scientific_name='Ursus');
SET @bovidae=(SELECT id FROM taxon WHERE parent_id=@artiodactyla AND scientific_name='Bovidae');
SET @cervidae=(SELECT id FROM taxon WHERE parent_id=@artiodactyla AND scientific_name='Cervidae');
SET @equidae=(SELECT id FROM taxon WHERE parent_id=@perissodactyla AND scientific_name='Equidae');
SET @phocoenidae=(SELECT id FROM taxon WHERE parent_id=@cetacea AND scientific_name='Phocoenidae');
SET @manidae=(SELECT id FROM taxon WHERE parent_id=@pholidota AND scientific_name='Manidae');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@bovidae,'藏羚属','Pantholops','GENUS',@tax_source,1),
  (@cervidae,'麋鹿属','Elaphurus','GENUS',@tax_source,1),
  (@equidae,'马属','Equus','GENUS',@tax_source,1),
  (@phocoenidae,'江豚属','Neophocaena','GENUS',@tax_source,1),
  (@manidae,'穿山甲属','Manis','GENUS',@tax_source,1);
SET @pantholops=(SELECT id FROM taxon WHERE parent_id=@bovidae AND scientific_name='Pantholops');
SET @elaphurus=(SELECT id FROM taxon WHERE parent_id=@cervidae AND scientific_name='Elaphurus');
SET @equus=(SELECT id FROM taxon WHERE parent_id=@equidae AND scientific_name='Equus');
SET @neophocaena=(SELECT id FROM taxon WHERE parent_id=@phocoenidae AND scientific_name='Neophocaena');
SET @manis=(SELECT id FROM taxon WHERE parent_id=@manidae AND scientific_name='Manis');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@panthera,'东北虎','Panthera tigris altaica','SPECIES',@tax_source,2),
  (@panthera,'金钱豹','Panthera pardus','SPECIES',@tax_source,3),
  (@ursus,'亚洲黑熊','Ursus thibetanus','SPECIES',@tax_source,1),
  (@pantholops,'藏羚羊','Pantholops hodgsonii','SPECIES',@tax_source,1),
  (@elaphurus,'麋鹿','Elaphurus davidianus','SPECIES',@tax_source,1),
  (@equus,'普氏野马','Equus przewalskii','SPECIES',@tax_source,1),
  (@neophocaena,'长江江豚','Neophocaena asiaeorientalis','SPECIES',@tax_source,1),
  (@manis,'中华穿山甲','Manis pentadactyla','SPECIES',@tax_source,1);
SET @tax_tiger=(SELECT id FROM taxon WHERE parent_id=@panthera AND scientific_name='Panthera tigris altaica');
SET @tax_leopard=(SELECT id FROM taxon WHERE parent_id=@panthera AND scientific_name='Panthera pardus');
SET @tax_blackbear=(SELECT id FROM taxon WHERE parent_id=@ursus AND scientific_name='Ursus thibetanus');
SET @tax_tibetanantelope=(SELECT id FROM taxon WHERE parent_id=@pantholops AND scientific_name='Pantholops hodgsonii');
SET @tax_miludeer=(SELECT id FROM taxon WHERE parent_id=@elaphurus AND scientific_name='Elaphurus davidianus');
SET @tax_przewalskihorse=(SELECT id FROM taxon WHERE parent_id=@equus AND scientific_name='Equus przewalskii');
SET @tax_finlessporpoise=(SELECT id FROM taxon WHERE parent_id=@neophocaena AND scientific_name='Neophocaena asiaeorientalis');
SET @tax_pangolin=(SELECT id FROM taxon WHERE parent_id=@manis AND scientific_name='Manis pentadactyla');

-- 鸟纲：鸡形目、鹳形目，以及已有鹤属下的黑颈鹤。
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@aves,'鸡形目','Galliformes','ORDER',@tax_source,3),
  (@aves,'鹳形目','Ciconiiformes','ORDER',@tax_source,4);
SET @galliformes=(SELECT id FROM taxon WHERE parent_id=@aves AND scientific_name='Galliformes');
SET @ciconiiformes=(SELECT id FROM taxon WHERE parent_id=@aves AND scientific_name='Ciconiiformes');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@galliformes,'雉科','Phasianidae','FAMILY',@tax_source,1),
  (@ciconiiformes,'鹳科','Ciconiidae','FAMILY',@tax_source,1);
SET @phasianidae=(SELECT id FROM taxon WHERE parent_id=@galliformes AND scientific_name='Phasianidae');
SET @ciconiidae=(SELECT id FROM taxon WHERE parent_id=@ciconiiformes AND scientific_name='Ciconiidae');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@phasianidae,'马鸡属','Crossoptilon','GENUS',@tax_source,1),
  (@phasianidae,'孔雀属','Pavo','GENUS',@tax_source,2),
  (@ciconiidae,'鹳属','Ciconia','GENUS',@tax_source,1);
SET @crossoptilon=(SELECT id FROM taxon WHERE parent_id=@phasianidae AND scientific_name='Crossoptilon');
SET @pavo=(SELECT id FROM taxon WHERE parent_id=@phasianidae AND scientific_name='Pavo');
SET @ciconia=(SELECT id FROM taxon WHERE parent_id=@ciconiidae AND scientific_name='Ciconia');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@crossoptilon,'褐马鸡','Crossoptilon mantchuricum','SPECIES',@tax_source,1),
  (@pavo,'绿孔雀','Pavo muticus','SPECIES',@tax_source,1),
  (@ciconia,'东方白鹳','Ciconia boyciana','SPECIES',@tax_source,1),
  (@grus,'黑颈鹤','Grus nigricollis','SPECIES',@tax_source,2);
SET @tax_brownpheasant=(SELECT id FROM taxon WHERE parent_id=@crossoptilon AND scientific_name='Crossoptilon mantchuricum');
SET @tax_greenpeafowl=(SELECT id FROM taxon WHERE parent_id=@pavo AND scientific_name='Pavo muticus');
SET @tax_orientalstork=(SELECT id FROM taxon WHERE parent_id=@ciconia AND scientific_name='Ciconia boyciana');
SET @tax_blackneckedcrane=(SELECT id FROM taxon WHERE parent_id=@grus AND scientific_name='Grus nigricollis');

-- 裸子植物：松柏目下的柏科、松科及水杉、银杉、金钱松、台湾杉、百山祖冷杉、南方红豆杉。
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@pinales,'柏科','Cupressaceae','FAMILY',@tax_source,2),
  (@pinales,'松科','Pinaceae','FAMILY',@tax_source,3);
SET @cupressaceae=(SELECT id FROM taxon WHERE parent_id=@pinales AND scientific_name='Cupressaceae');
SET @pinaceae=(SELECT id FROM taxon WHERE parent_id=@pinales AND scientific_name='Pinaceae');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@cupressaceae,'水杉属','Metasequoia','GENUS',@tax_source,1),
  (@cupressaceae,'台湾杉属','Taiwania','GENUS',@tax_source,2),
  (@pinaceae,'银杉属','Cathaya','GENUS',@tax_source,1),
  (@pinaceae,'金钱松属','Pseudolarix','GENUS',@tax_source,2),
  (@pinaceae,'冷杉属','Abies','GENUS',@tax_source,3);
SET @metasequoia=(SELECT id FROM taxon WHERE parent_id=@cupressaceae AND scientific_name='Metasequoia');
SET @taiwania=(SELECT id FROM taxon WHERE parent_id=@cupressaceae AND scientific_name='Taiwania');
SET @cathaya=(SELECT id FROM taxon WHERE parent_id=@pinaceae AND scientific_name='Cathaya');
SET @pseudolarix=(SELECT id FROM taxon WHERE parent_id=@pinaceae AND scientific_name='Pseudolarix');
SET @abies=(SELECT id FROM taxon WHERE parent_id=@pinaceae AND scientific_name='Abies');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@metasequoia,'水杉','Metasequoia glyptostroboides','SPECIES',@tax_source,1),
  (@taiwania,'台湾杉','Taiwania cryptomerioides','SPECIES',@tax_source,1),
  (@cathaya,'银杉','Cathaya argyrophylla','SPECIES',@tax_source,1),
  (@pseudolarix,'金钱松','Pseudolarix amabilis','SPECIES',@tax_source,1),
  (@abies,'百山祖冷杉','Abies beshanzuensis','SPECIES',@tax_source,1),
  (@taxus,'南方红豆杉','Taxus wallichiana','SPECIES',@tax_source,2);
SET @tax_metasequoia=(SELECT id FROM taxon WHERE parent_id=@metasequoia AND scientific_name='Metasequoia glyptostroboides');
SET @tax_taiwania=(SELECT id FROM taxon WHERE parent_id=@taiwania AND scientific_name='Taiwania cryptomerioides');
SET @tax_cathaya=(SELECT id FROM taxon WHERE parent_id=@cathaya AND scientific_name='Cathaya argyrophylla');
SET @tax_pseudolarix=(SELECT id FROM taxon WHERE parent_id=@pseudolarix AND scientific_name='Pseudolarix amabilis');
SET @tax_abies=(SELECT id FROM taxon WHERE parent_id=@abies AND scientific_name='Abies beshanzuensis');
SET @tax_southernyew=(SELECT id FROM taxon WHERE parent_id=@taxus AND scientific_name='Taxus wallichiana');

-- 被子植物：锦葵目、木兰目、壳斗目及其代表种。
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@magnoliopsida,'锦葵目','Malvales','ORDER',@tax_source,2),
  (@magnoliopsida,'木兰目','Magnoliales','ORDER',@tax_source,3),
  (@magnoliopsida,'壳斗目','Fagales','ORDER',@tax_source,4);
SET @malvales=(SELECT id FROM taxon WHERE parent_id=@magnoliopsida AND scientific_name='Malvales');
SET @magnoliales=(SELECT id FROM taxon WHERE parent_id=@magnoliopsida AND scientific_name='Magnoliales');
SET @fagales=(SELECT id FROM taxon WHERE parent_id=@magnoliopsida AND scientific_name='Fagales');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@malvales,'龙脑香科','Dipterocarpaceae','FAMILY',@tax_source,1),
  (@magnoliales,'木兰科','Magnoliaceae','FAMILY',@tax_source,1),
  (@fagales,'桦木科','Betulaceae','FAMILY',@tax_source,1);
SET @dipterocarpaceae=(SELECT id FROM taxon WHERE parent_id=@malvales AND scientific_name='Dipterocarpaceae');
SET @magnoliaceae=(SELECT id FROM taxon WHERE parent_id=@magnoliales AND scientific_name='Magnoliaceae');
SET @betulaceae=(SELECT id FROM taxon WHERE parent_id=@fagales AND scientific_name='Betulaceae');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@dipterocarpaceae,'望天树属','Parashorea','GENUS',@tax_source,1),
  (@magnoliaceae,'华盖木属','Manglietiastrum','GENUS',@tax_source,1),
  (@betulaceae,'鹅耳枥属','Carpinus','GENUS',@tax_source,1);
SET @parashorea=(SELECT id FROM taxon WHERE parent_id=@dipterocarpaceae AND scientific_name='Parashorea');
SET @manglietiastrum=(SELECT id FROM taxon WHERE parent_id=@magnoliaceae AND scientific_name='Manglietiastrum');
SET @carpinus=(SELECT id FROM taxon WHERE parent_id=@betulaceae AND scientific_name='Carpinus');

INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@parashorea,'望天树','Parashorea chinensis','SPECIES',@tax_source,1),
  (@manglietiastrum,'华盖木','Manglietiastrum sinicum','SPECIES',@tax_source,1),
  (@carpinus,'普陀鹅耳枥','Carpinus putoensis','SPECIES',@tax_source,1);
SET @tax_parashorea=(SELECT id FROM taxon WHERE parent_id=@parashorea AND scientific_name='Parashorea chinensis');
SET @tax_manglietiastrum=(SELECT id FROM taxon WHERE parent_id=@manglietiastrum AND scientific_name='Manglietiastrum sinicum');
SET @tax_carpinus=(SELECT id FROM taxon WHERE parent_id=@carpinus AND scientific_name='Carpinus putoensis');

-- 苏铁类：单独一门一纲一目一科，补德保苏铁。
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@plantae,'苏铁门','Cycadophyta','PHYLUM',@tax_source,3);
SET @cycadophyta=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@cycadophyta,'苏铁纲','Cycadopsida','CLASS',@tax_source,1);
SET @cycadopsida=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@cycadopsida,'苏铁目','Cycadales','ORDER',@tax_source,1);
SET @cycadales=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@cycadales,'苏铁科','Cycadaceae','FAMILY',@tax_source,1);
SET @cycadaceae=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@cycadaceae,'苏铁属','Cycas','GENUS',@tax_source,1);
SET @cycas=LAST_INSERT_ID();
INSERT INTO taxon(parent_id,name_zh,scientific_name,rank_code,source,sort_no) VALUES
  (@cycas,'德保苏铁','Cycas debaoensis','SPECIES',@tax_source,1);
SET @tax_cycas=LAST_INSERT_ID();

-- 30 个物种档案：全部关联到上面的“种”级分类，状态设为已审核，便于演示公开浏览。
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
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_tiger,'东北虎','Panthera tigris altaica','ANIMAL',
 '东北长白山、完达山等针阔混交林与红松林。',
 '体型最大的虎亚种，毛色淡黄，黑色条纹较疏，尾粗。',
 '分布于俄罗斯远东和中国东北，野生种群稀少，是森林生态系统旗舰物种。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_leopard,'金钱豹','Panthera pardus','ANIMAL',
 '华北、西南山地森林与灌丛。',
 '毛色金黄，全身布满黑色环状斑纹，善攀爬。',
 '分布较广但种群碎片化，对森林覆盖和猎物资源要求较高。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_blackbear,'亚洲黑熊','Ursus thibetanus','ANIMAL',
 '中国东北、华北、西南的温带与亚热带森林。',
 '全身黑色，胸前有白色V形斑，耳大，四肢粗壮。',
 '杂食性熊类，善攀爬和游泳，冬季有冬眠习性。',
 @species_source,'国家二级重点保护野生动物','APPROVED',@maintainer),
(@tax_tibetanantelope,'藏羚羊','Pantholops hodgsonii','ANIMAL',
 '青藏高原高寒荒漠草原与湖盆。',
 '雄性有细长角，鼻部宽，毛厚，适应高寒缺氧环境。',
 '青藏高原特有物种，季节性迁徙产仔，曾因非法捕猎数量锐减。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_miludeer,'麋鹿','Elaphurus davidianus','ANIMAL',
 '长江中下游湿地、沼泽和草地。',
 '角多回分枝，尾长，蹄宽大，善游泳。',
 '原产中国，曾野外灭绝，通过人工种群重引入逐步恢复。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_przewalskihorse,'普氏野马','Equus przewalskii','ANIMAL',
 '新疆准噶尔盆地荒漠草原。',
 '体型健壮，鬃毛直立，无额毛，毛色沙黄。',
 '现存唯一野生马种，曾野外灭绝，通过再引入建立种群。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_finlessporpoise,'长江江豚','Neophocaena asiaeorientalis','ANIMAL',
 '长江干流、洞庭湖和鄱阳湖。',
 '体形较小，头部圆钝，无背鳍，全身灰黑色。',
 '长江特有淡水鲸类，种群数量稀少，受航运、污染和渔业活动影响。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_pangolin,'中华穿山甲','Manis pentadactyla','ANIMAL',
 '中国南方亚热带森林、灌丛和农田边缘。',
 '全身覆盖角质鳞片，四肢短，爪发达，善掘洞。',
 '以蚂蚁和白蚁为食，受非法贸易威胁，保护形势严峻。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_brownpheasant,'褐马鸡','Crossoptilon mantchuricum','ANIMAL',
 '山西、河北、北京等地华北山地针叶林和针阔混交林。',
 '体羽褐色，尾羽蓬松，脸部和腿红色。',
 '中国特有雉类，分布区狭窄，是华北山地森林保护的标志物种。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_greenpeafowl,'绿孔雀','Pavo muticus','ANIMAL',
 '云南南部热带季雨林和河谷。',
 '雄鸟尾上覆羽延长成尾屏，翠绿色并具金属光泽。',
 '中国唯一的原生孔雀，种群数量少，栖息地受水电和农业开发影响。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_blackneckedcrane,'黑颈鹤','Grus nigricollis','ANIMAL',
 '青藏高原和高原湿地繁殖，云南、贵州等地越冬。',
 '头颈黑色，体羽灰白，头顶有红色裸区。',
 '唯一在高原繁殖的鹤类，对湿地环境变化十分敏感。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_orientalstork,'东方白鹳','Ciconia boyciana','ANIMAL',
 '东北湿地繁殖，长江中下游湿地越冬。',
 '体羽白色，翅黑色，喙长而粗，腿红色。',
 '大型涉禽，依赖浅水湿地和鱼类资源，种群数量稀少。',
 @species_source,'国家一级重点保护野生动物','APPROVED',@maintainer),
(@tax_metasequoia,'水杉','Metasequoia glyptostroboides','PLANT',
 '湖北利川、重庆石柱等地湿润山地沟谷。',
 '落叶乔木，树干通直，叶片羽状排列，秋季变为红褐色。',
 '珍稀孑遗植物，被称为“活化石”，野生种群极少，栽培广泛。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_cathaya,'银杉','Cathaya argyrophylla','PLANT',
 '广西、贵州、湖南等地亚热带山地。',
 '常绿乔木，叶条形，叶背有两条银白色气孔带。',
 '中国特有孑遗植物，野生种群小且分布破碎。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_pseudolarix,'金钱松','Pseudolarix amabilis','PLANT',
 '江苏、浙江、安徽、江西等地亚热带山地。',
 '落叶乔木，叶片条形，短枝上簇生，秋季金黄。',
 '中国特有树种，兼具观赏和科研价值。',
 @species_source,'国家二级重点保护野生植物','APPROVED',@maintainer),
(@tax_taiwania,'台湾杉','Taiwania cryptomerioides','PLANT',
 '台湾、云南、贵州等地中高海拔山地森林。',
 '常绿大乔木，树干通直，叶鳞状钻形。',
 '亚洲珍稀针叶树，树体高大，野生种群数量少。',
 @species_source,'国家二级重点保护野生植物','APPROVED',@maintainer),
(@tax_abies,'百山祖冷杉','Abies beshanzuensis','PLANT',
 '浙江庆元百山祖海拔1700米左右山地。',
 '常绿乔木，叶条形，球果直立。',
 '中国特有极危植物，野生个体数量极少，被誉为“植物大熊猫”。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_southernyew,'南方红豆杉','Taxus wallichiana','PLANT',
 '中国南方山地常绿阔叶林和针阔混交林。',
 '常绿乔木，叶条形，种子外有红色假种皮。',
 '红豆杉属植物，含紫杉醇，野生资源受严格保护。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_parashorea,'望天树','Parashorea chinensis','PLANT',
 '云南南部热带季雨林。',
 '常绿大乔木，树干高大通直，可达七八十米。',
 '热带雨林标志性树种，对研究热带森林生态有重要价值。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_manglietiastrum,'华盖木','Manglietiastrum sinicum','PLANT',
 '云南东南部山地常绿阔叶林。',
 '常绿乔木，叶革质，花大而芳香。',
 '中国特有极危植物，野生个体极少，被称为“植物界大熊猫”。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_carpinus,'普陀鹅耳枥','Carpinus putoensis','PLANT',
 '浙江舟山普陀山。',
 '落叶乔木，叶卵形，果序下垂。',
 '中国特有极危植物，野生母株仅存一株，通过繁育扩大种群。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer),
(@tax_cycas,'德保苏铁','Cycas debaoensis','PLANT',
 '广西德保等地石灰岩山地。',
 '苏铁类植物，羽叶三回分叉，种子大。',
 '中国特有苏铁，分布范围窄，对石灰岩生境依赖强。',
 @species_source,'国家一级重点保护野生植物','APPROVED',@maintainer);

-- 3 篇已发布科普文章，作者使用上面的 @maintainer。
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

-- 每个物种自动生成一个 SPECIES 节点，节点名称/简介直接取自物种档案。
INSERT INTO knowledge_entity(entity_type,name,description,source,species_id)
SELECT 'SPECIES',name_zh,CONCAT('物种档案：',introduction),@species_source,id
FROM species;

-- 人工维护的独立节点：生境和食物。
INSERT INTO knowledge_entity(entity_type,name,description,source) VALUES
('HABITAT','高山竹林','大熊猫活动的高海拔竹林生境。',@species_source),
('HABITAT','山地湿地','朱鹮与丹顶鹤利用的湿地、稻田和浅水环境。',@species_source),
('HABITAT','高寒山地','雪豹活动的裸岩、草甸与高山峡谷。',@species_source),
('HABITAT','亚高山针阔混交林','川金丝猴栖息的针阔混交林。',@species_source),
('HABITAT','山地常绿阔叶林','珙桐等珍稀植物生长的湿润山地森林。',@species_source),
('HABITAT','东北针阔混交林','东北虎活动的红松阔叶混交林。',@species_source),
('HABITAT','华北山地针叶林','褐马鸡栖息的华北山地针叶林和针阔混交林。',@species_source),
('HABITAT','温带与亚热带森林','亚洲黑熊分布的温带和亚热带森林。',@species_source),
('HABITAT','高寒荒漠草原','藏羚羊活动的高寒荒漠草原与湖盆。',@species_source),
('HABITAT','湿地与沼泽','麋鹿和东方白鹳利用的湿地、沼泽与浅水环境。',@species_source),
('HABITAT','荒漠草原','普氏野马活动的准噶尔盆地荒漠草原。',@species_source),
('HABITAT','长江干流与湖泊','长江江豚栖息的长江干流、洞庭湖和鄱阳湖。',@species_source),
('HABITAT','亚热带森林','中华穿山甲活动的南方亚热带森林与灌丛。',@species_source),
('HABITAT','热带季雨林','绿孔雀和望天树分布的热带季雨林。',@species_source),
('HABITAT','高原湿地','黑颈鹤繁殖和停歇的高原湿地。',@species_source),
('HABITAT','山地湿润沟谷','水杉野生种群所在的湿润山地沟谷。',@species_source),
('HABITAT','亚热带山地','银杉、金钱松、台湾杉等分布的亚热带山地。',@species_source),
('HABITAT','石灰岩山地','德保苏铁生长的石灰岩山地。',@species_source),
('FOOD','竹类','大熊猫的主要食物。',@species_source),
('FOOD','小鱼与水生昆虫','朱鹮等涉禽的食物来源。',@species_source),
('FOOD','植物嫩叶与果实','川金丝猴、亚洲黑熊等的重要食物。',@species_source),
('FOOD','大型有蹄类','东北虎的主要猎物。',@species_source),
('FOOD','中型哺乳动物','金钱豹的主要猎物。',@species_source),
('FOOD','高原草本植物','藏羚羊的主要食物。',@species_source),
('FOOD','水生植物','麋鹿等湿地动物的食物。',@species_source),
('FOOD','鱼类','长江江豚和东方白鹳的主要食物。',@species_source),
('FOOD','蚂蚁与白蚁','中华穿山甲的主要食物。',@species_source),
('FOOD','荒漠草本植物','普氏野马的主要食物。',@species_source),
('FOOD','植物种子与昆虫','褐马鸡和绿孔雀的食物来源。',@species_source),
('FOOD','水生植物与小动物','黑颈鹤的重要食物。',@species_source);

-- 3 篇文章各生成一个 ARTICLE 节点，标题和来源取自文章档案。
INSERT INTO knowledge_entity(entity_type,name,description,source,article_id)
SELECT 'ARTICLE',title,NULL,source,id FROM article WHERE deleted_at IS NULL;

-- 9 条知识关系：用“物种节点 JOIN 节点名称”的方式取 ID，避免硬编码自增编号。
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

-- 新增物种的栖息地关系：22 个物种各关联一个生境。
INSERT INTO knowledge_relation(subject_id,predicate,object_id,source,review_status)
SELECT s.id,'栖息于',o.id,@species_source,'APPROVED'
FROM knowledge_entity s JOIN knowledge_entity o ON o.entity_type='HABITAT'
WHERE s.entity_type='SPECIES' AND (
  (s.name='东北虎' AND o.name='东北针阔混交林') OR
  (s.name='金钱豹' AND o.name='山地常绿阔叶林') OR
  (s.name='亚洲黑熊' AND o.name='温带与亚热带森林') OR
  (s.name='藏羚羊' AND o.name='高寒荒漠草原') OR
  (s.name='麋鹿' AND o.name='湿地与沼泽') OR
  (s.name='普氏野马' AND o.name='荒漠草原') OR
  (s.name='长江江豚' AND o.name='长江干流与湖泊') OR
  (s.name='中华穿山甲' AND o.name='亚热带森林') OR
  (s.name='褐马鸡' AND o.name='华北山地针叶林') OR
  (s.name='绿孔雀' AND o.name='热带季雨林') OR
  (s.name='黑颈鹤' AND o.name='高原湿地') OR
  (s.name='东方白鹳' AND o.name='湿地与沼泽') OR
  (s.name='水杉' AND o.name='山地湿润沟谷') OR
  (s.name='银杉' AND o.name='亚热带山地') OR
  (s.name='金钱松' AND o.name='亚热带山地') OR
  (s.name='台湾杉' AND o.name='亚热带山地') OR
  (s.name='百山祖冷杉' AND o.name='亚热带山地') OR
  (s.name='南方红豆杉' AND o.name='山地常绿阔叶林') OR
  (s.name='望天树' AND o.name='热带季雨林') OR
  (s.name='华盖木' AND o.name='山地常绿阔叶林') OR
  (s.name='普陀鹅耳枥' AND o.name='亚热带山地') OR
  (s.name='德保苏铁' AND o.name='石灰岩山地')
);

-- 新增动物的取食关系：12 条。
INSERT INTO knowledge_relation(subject_id,predicate,object_id,source,review_status)
SELECT s.id,'取食',o.id,@species_source,'APPROVED'
FROM knowledge_entity s JOIN knowledge_entity o ON o.entity_type='FOOD'
WHERE s.entity_type='SPECIES' AND (
  (s.name='东北虎' AND o.name='大型有蹄类') OR
  (s.name='金钱豹' AND o.name='中型哺乳动物') OR
  (s.name='亚洲黑熊' AND o.name='植物嫩叶与果实') OR
  (s.name='藏羚羊' AND o.name='高原草本植物') OR
  (s.name='麋鹿' AND o.name='水生植物') OR
  (s.name='普氏野马' AND o.name='荒漠草本植物') OR
  (s.name='长江江豚' AND o.name='鱼类') OR
  (s.name='中华穿山甲' AND o.name='蚂蚁与白蚁') OR
  (s.name='褐马鸡' AND o.name='植物种子与昆虫') OR
  (s.name='绿孔雀' AND o.name='植物种子与昆虫') OR
  (s.name='黑颈鹤' AND o.name='水生植物与小动物') OR
  (s.name='东方白鹳' AND o.name='鱼类')
);

-- 3 篇文章节点分别介绍对应物种，让文章也进入知识图谱。
INSERT INTO knowledge_relation(subject_id,predicate,object_id,source,review_status)
SELECT a.id,'介绍',s.id,@species_source,'APPROVED'
FROM knowledge_entity a JOIN knowledge_entity s ON s.entity_type='SPECIES'
WHERE a.entity_type='ARTICLE' AND (
  (a.name='大熊猫：从“濒危”到“易危”的保护之路' AND s.name='大熊猫') OR
  (a.name='朱鹮的野外重生' AND s.name='朱鹮') OR
  (a.name='珙桐：山林里的“中国鸽子树”' AND s.name='珙桐')
);

-- 20 组问答样例：每个问题一个会话、一条用户消息、一条助手回答和至少一条真实引用。
-- 用临时表批量插入，避免逐条写 20 遍 SET @session=LAST_INSERT_ID()。
CREATE TEMPORARY TABLE tmp_qa(question VARCHAR(160) NOT NULL, answer TEXT NOT NULL);
INSERT INTO tmp_qa(question,answer) VALUES
('大熊猫吃什么','大熊猫以竹类为主食，也会取食少量其他植物。它的食性高度特化，竹林质量直接影响种群生存。'),
('大熊猫生活在哪里','大熊猫主要分布在四川、陕西和甘肃海拔1200至3400米的竹林生境，高山竹林是它最重要的栖息环境。'),
('朱鹮为什么曾经濒危','朱鹮曾广泛分布于东亚，20世纪中期以后种群急剧下降；1981年在陕西洋县重新发现7只野生个体后，通过就地保护和人工繁育逐步恢复。'),
('丹顶鹤在哪里越冬','丹顶鹤在东北沼泽湿地繁殖，冬季迁往长江下游及沿海滩涂等湿地越冬，对湿地环境变化十分敏感。'),
('雪豹生活在什么环境','雪豹主要活动在青藏高原及周边海拔2500至5000米的高山裸岩、草甸和峡谷，高寒山地是它的典型栖息环境。'),
('川金丝猴吃什么','川金丝猴以植物嫩叶、果实和树皮为食，栖息的亚高山针阔混交林为它提供了主要食物来源。'),
('银杏为什么叫活化石','银杏是现存最古老的裸子植物之一，形态特征在漫长地质历史中变化很小，因此被称为“活化石”。'),
('珙桐为什么叫鸽子树','珙桐花序基部有两枚大型白色苞片，形似白鸽展翅，因此被称为“中国鸽子树”。'),
('红豆杉有什么药用价值','红豆杉的树皮和枝叶含有紫杉醇，是重要的药用植物资源，但野生资源受到严格保护。'),
('东北虎主要分布在哪里','东北虎分布于俄罗斯远东和中国东北，主要活动在长白山、完达山等针阔混交林与红松林中。'),
('金钱豹有什么特征','金钱豹毛色金黄，全身布满黑色环状斑纹，善于攀爬，是山地森林中的顶级捕食者之一。'),
('亚洲黑熊吃什么','亚洲黑熊是杂食性熊类，取食植物嫩叶、果实、昆虫和小型动物，冬季有冬眠习性。'),
('藏羚羊为什么要迁徙','藏羚羊生活在青藏高原高寒荒漠草原，雌性会季节性迁徙到产仔地集中繁殖，这是适应高寒环境的重要行为。'),
('麋鹿曾经野外灭绝了吗','麋鹿原产中国，曾一度野外灭绝，后来依靠人工种群重引入，在长江中下游湿地逐步恢复。'),
('长江江豚生活在哪里','长江江豚是长江特有的淡水鲸类，主要生活在长江干流、洞庭湖和鄱阳湖，受航运和渔业活动影响较大。'),
('中华穿山甲吃什么','中华穿山甲主要取食蚂蚁和白蚁，依靠发达的爪子掘洞觅食，受非法贸易威胁严重。'),
('绿孔雀和蓝孔雀有什么区别','绿孔雀是中国唯一的原生孔雀，雄鸟尾屏呈翠绿色并具金属光泽，主要分布于云南南部热带季雨林。'),
('黑颈鹤在哪里繁殖','黑颈鹤是唯一在高原繁殖的鹤类，主要在青藏高原湿地繁殖，冬季迁往云南、贵州等地越冬。'),
('水杉为什么是活化石','水杉是珍稀孑遗植物，曾在地层化石中被发现，20世纪在中国重新发现活体，因此被称为“活化石”。'),
('望天树有多高','望天树是热带雨林中的高大乔木，树干通直，可达七八十米，是热带雨林标志性树种。');

INSERT INTO chat_session(user_id,title)
SELECT @maintainer,question FROM tmp_qa;

INSERT INTO chat_message(session_id,message_type,content,answer_mode)
SELECT cs.id,'USER',q.question,NULL
FROM chat_session cs JOIN tmp_qa q ON cs.title=q.question
WHERE cs.user_id=@maintainer AND cs.deleted_at IS NULL;

INSERT INTO chat_message(session_id,message_type,content,answer_mode)
SELECT cs.id,'ASSISTANT',q.answer,'TEMPLATE'
FROM chat_session cs JOIN tmp_qa q ON cs.title=q.question
WHERE cs.user_id=@maintainer AND cs.deleted_at IS NULL;

CREATE TEMPORARY TABLE tmp_qa_ref(question VARCHAR(160) NOT NULL, entity_name VARCHAR(180) NOT NULL);
INSERT INTO tmp_qa_ref(question,entity_name) VALUES
('大熊猫吃什么','大熊猫'),('大熊猫吃什么','竹类'),
('大熊猫生活在哪里','大熊猫'),('大熊猫生活在哪里','高山竹林'),
('朱鹮为什么曾经濒危','朱鹮'),('朱鹮为什么曾经濒危','山地湿地'),
('丹顶鹤在哪里越冬','丹顶鹤'),('丹顶鹤在哪里越冬','山地湿地'),
('雪豹生活在什么环境','雪豹'),('雪豹生活在什么环境','高寒山地'),
('川金丝猴吃什么','川金丝猴'),('川金丝猴吃什么','植物嫩叶与果实'),
('银杏为什么叫活化石','银杏'),
('珙桐为什么叫鸽子树','珙桐'),
('红豆杉有什么药用价值','红豆杉'),
('东北虎主要分布在哪里','东北虎'),('东北虎主要分布在哪里','东北针阔混交林'),
('金钱豹有什么特征','金钱豹'),
('亚洲黑熊吃什么','亚洲黑熊'),('亚洲黑熊吃什么','植物嫩叶与果实'),
('藏羚羊为什么要迁徙','藏羚羊'),('藏羚羊为什么要迁徙','高寒荒漠草原'),
('麋鹿曾经野外灭绝了吗','麋鹿'),('麋鹿曾经野外灭绝了吗','湿地与沼泽'),
('长江江豚生活在哪里','长江江豚'),('长江江豚生活在哪里','长江干流与湖泊'),
('中华穿山甲吃什么','中华穿山甲'),('中华穿山甲吃什么','蚂蚁与白蚁'),
('绿孔雀和蓝孔雀有什么区别','绿孔雀'),('绿孔雀和蓝孔雀有什么区别','热带季雨林'),
('黑颈鹤在哪里繁殖','黑颈鹤'),('黑颈鹤在哪里繁殖','高原湿地'),
('水杉为什么是活化石','水杉'),
('望天树有多高','望天树');

INSERT INTO answer_reference(message_id,entity_id,note)
SELECT m.id,e.id,'模板问答匹配'
FROM tmp_qa_ref r
JOIN chat_session cs ON cs.title=r.question
JOIN chat_message m ON m.session_id=cs.id AND m.message_type='ASSISTANT'
JOIN knowledge_entity e ON e.name=r.entity_name AND e.deleted_at IS NULL
WHERE cs.user_id=@maintainer AND cs.deleted_at IS NULL;

DROP TEMPORARY TABLE tmp_qa;
DROP TEMPORARY TABLE tmp_qa_ref;

COMMIT;
