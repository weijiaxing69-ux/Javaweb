# 数据库脚本

最终设计为 51 张基础表、8 个普通视图。schema/ 保存本次设计的基线脚本，后端启动不会自动执行这些 SQL。社区敏感词词库使用 sensitive_word 表。

1. 手动创建空业务库，可参考 bootstrap/ 中的建库脚本。
2. 选择该空库，依次执行 schema/01_基础表.sql、schema/02_只读视图.sql、schema/03_基础角色种子.sql。
3. 基础角色种子不创建用户和演示账号；数据库账号、权限和连接口令需本地配置。

## 演示账号与演示数据

空库建好基础表后，先执行 `migrations/20261210_01_question_close_reopen.sql` 和 `migrations/20261212_01_allow_field_site_media.sql`，再按顺序执行演示数据脚本。20261209 的两个迁移已并入当前基线 schema，新库无需重复执行。

```text
seeds/08_demo_accounts.sql        -- 9 个演示账号、2 个单位、3 个作业区、2 个项目
seeds/06_knowledge_catalog_demo.sql -- 30 个物种、分类树、科普文章与知识关系
seeds/07_demo_volume.sql          -- 60 个样本、20 条观察、10 篇帖子、10 个专家问题
seeds/09_execution_demo.sql       -- 2 个额外项目、2 个作业区、7 个地面/无人机任务及执行媒体关联
seeds/10_multi_unit_fieldwork_demo.sql -- 补齐为4个单位、10个作业区、每区3个分区、8个项目和18个任务
```

执行 `09_execution_demo.sql` 前，先运行 `seeds/install_demo_media.ps1`，把 `课设/测试媒体文件/` 中的照片和音频复制到后端文件存储目录。脚本默认同时写入 `backend/runtime/uploads` 与 `runtime/uploads`，覆盖从 backend 目录或项目根目录启动后端的情况；如果 `SENZHI_STORAGE_ROOT` 配置为其他目录，可用 `-StorageRoot` 指向该目录。媒体文件目录含作者与许可说明。

`seeds/08_demo_accounts.sql` 里的账号密码统一为 **123456**：

| 账号 | 角色 |
| --- | --- |
| fw_admin | 超级管理员 |
| fw_manager_a / fw_manager_b | 单位管理者（单位 A / B） |
| fw_worker_a / fw_worker_b / fw_worker_a2 | 作业人员 |
| fw_manager_c / fw_manager_d | 单位管理者（单位 C / D） |
| fw_worker_c / fw_worker_d | 作业人员（单位 C / D） |
| fw_user / fw_user2 | 注册用户 |
| expert_demo | 注册用户 + 专家 |

这些脚本只用于空库或空业务数据集，重复执行会因唯一约束或重复插入失败。完整执行后有4个单位、10个作业区（每区3个分区）、8个项目和18个任务；每个单位有自己的管理者和执行人员，每个项目至少关联2个任务。`07_demo_volume.sql` 中的计划点只会在已存在对应 `task_plan` 时插入，新库没有演示任务时会自动跳过这一段。

已有业务库不要直接重跑基础表脚本；后续结构变更统一在 migrations/ 增加经过审核的增量 SQL，初始化业务数据放 seeds/。schema/ 是建新库的基线，不是已开发的业务实现。

成员2知识服务页面和接口需要 taxon、species、favorite、knowledge_entity、knowledge_relation、article、chat_session、chat_message、answer_reference 与 expert_question 等表。确认知识表为空后，可执行 seeds/06_knowledge_catalog_demo.sql 加入30个教学物种、3篇已发布科普和知识关系。该脚本只使用 DML，适用于没有建临时表权限的应用账号；不要在已有知识数据的库重复执行。问答会话可由知识页面创建。

成员5负责8张表；成员6负责9张表。计划草稿和发布版本统一保存于成员6的 task_plan，以 DRAFT/PUBLISHED 区分；field_task 不再保存 draft_plan 字段。状态和当前计划版本通过成员5的受控 Service 更新。

详细 ER 图、分工、字段字典及接口约定见项目外同级的 项目资料（非代码）/。modules/ 保留模块数据库协作目录；diagrams/ 保留开发用图目录占位。
