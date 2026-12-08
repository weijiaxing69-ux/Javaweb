# 数据库脚本（成员2知识模块）

本目录保留知识模块运行所需的建库、基础表、视图、角色和演示数据。

## 初始化顺序

在空库 `senzhi` 中依次执行：

1. `bootstrap/000_create_database.sql`：创建数据库（如尚未创建）。
2. `schema/01_基础表.sql`：平台基础表；知识模块使用分类、物种、文章、知识节点、关系、收藏、问答等表。
3. `schema/02_只读视图.sql`：包含 `v_species_sample_counts` 等只读视图。
4. `schema/03_基础角色种子.sql`：创建固定角色，不创建用户和密码。
5. `seeds/06_knowledge_demo.sql`：30 个真实物种、106 个分类节点、3 篇科普文章、63 个知识节点、46 条知识关系、20 组问答样例。

## 说明

- `01_基础表.sql` 是平台共享基线，保留全部基础表；不要只截取知识表，否则登录、样本计数视图等会缺依赖。
- `03_基础角色种子.sql` 不内置账号；演示账号使用本机已有账号，或按课程初始化流程创建超级管理员。
- 物种图片在 `backend/src/main/resources/static/species-images/`，来源和许可见 `sources.json`。
- 知识模块表结构、约束和设计说明见 `modules/knowledge/README.md`。
