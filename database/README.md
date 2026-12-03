# 数据库脚本

最终设计为 50 张基础表、8 个普通视图。schema/ 保存本次设计的基线脚本，后端启动不会自动执行这些 SQL。

1. 手动创建空业务库，可参考 bootstrap/ 中的建库脚本。
2. 选择该空库，依次执行 schema/01_基础表.sql、schema/02_只读视图.sql、schema/03_基础角色种子.sql。
3. 基础角色种子不创建用户和演示账号；数据库账号、权限和连接口令需本地配置。

已有业务库不要直接重跑基础表脚本；后续结构变更统一在 migrations/ 增加经过审核的增量 SQL，初始化业务数据放 seeds/。schema/ 是建新库的基线，不是已开发的业务实现。

seeds/05_fieldwork_demo.sql 为成员5外业演示数据；seeds/06_knowledge_demo.sql 为成员2知识模块演示数据，包含真实物种、分类树、科普文章与知识关系。知识模块的本地物种图片位于 backend/src/main/resources/static/species-images/，来源和许可见该目录的 sources.json。

成员5负责8张表；成员6负责9张表。计划草稿和发布版本统一保存于成员6的 task_plan，以 DRAFT/PUBLISHED 区分；field_task 不再保存 draft_plan 字段。状态和当前计划版本通过成员5的受控 Service 更新。

详细 ER 图、分工、字段字典及接口约定见项目外同级的 项目资料（非代码）/。modules/ 保留模块数据库协作目录；diagrams/ 保留开发用图目录占位。