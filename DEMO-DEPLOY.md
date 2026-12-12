# 演示部署说明

这份源码包不包含 `node_modules`、`target`、`dist`、本机运行目录和数据库数据，首次运行需要准备环境并初始化数据库。

## 1. 环境

- JDK 17 或更高版本
- Maven 3.9+
- Node.js 18+
- MySQL 8

## 2. 初始化数据库

创建空库（本机 `local` 配置默认连接 `senzhi_demo`），然后在空库中依次执行：

```text
database/schema/01_基础表.sql
database/schema/02_只读视图.sql
database/schema/03_基础角色种子.sql
database/migrations/20261210_01_question_close_reopen.sql
database/migrations/20261212_01_allow_field_site_media.sql
database/seeds/08_demo_accounts.sql
database/seeds/06_knowledge_catalog_demo.sql
database/seeds/07_demo_volume.sql
database/seeds/09_execution_demo.sql
database/seeds/10_multi_unit_fieldwork_demo.sql
```

执行 09 前运行 `database/seeds/install_demo_media.ps1`，将测试照片和音频复制到后端文件存储目录。前两个 20261209 迁移已经并入当前基线 schema，新库不需要重复执行。全部完成后会有4个单位、10个作业区、每区3个分区、8个项目和18个任务；每个项目至少有两个任务，每个单位都有独立的管理员和执行员账号。

## 3. 配置并启动后端

把 `backend/src/main/resources/application-local.example.yml` 复制为同目录的 `application-local.yml`，填写数据库地址、账号和密码，然后：

```bash
mvn -pl backend spring-boot:run -Dspring-boot.run.profiles=local
```

后端地址：http://localhost:8080 ，健康检查：http://localhost:8080/api/health 。

## 4. 启动前端

```bash
cd web
npm ci
npm run dev
```

浏览器打开 http://localhost:5173 。

## 5. 演示账号

密码统一为 `123456`：

| 账号 | 角色 |
| --- | --- |
| fw_admin | 超级管理员 |
| fw_manager_a | 单位管理者（演示林地调查单位A） |
| fw_worker_a | 作业人员（单位A） |
| fw_manager_b | 单位管理者（演示湿地调查单位B） |
| fw_worker_b | 作业人员（单位B） |
| fw_worker_a2 | 作业人员（单位A） |
| fw_manager_c / fw_worker_c | 单位C管理员 / 作业人员 |
| fw_manager_d / fw_worker_d | 单位D管理员 / 作业人员 |
| fw_user / fw_user2 | 注册用户 |
| expert_demo | 专家 |

## 6. 说明

- 知图（图片识别）需要配置百度图像识别的 API Key；知音（鸟声识别）需要本机 BirdNET 服务。未配置时其余模块可正常演示，识别接口会返回相应错误提示。
- 演示样本没有真实媒体文件，样本缩略图会显示占位块，这是演示数据本身的限制。
- `seeds/` 只适合空业务数据集，重复执行会因唯一约束或重复插入失败。
