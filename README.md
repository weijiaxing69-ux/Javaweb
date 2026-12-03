# 森知平台开发工程

## 使用 VS Code 开发

本机已配置 `.vscode/settings.json`、`tasks.json`、`launch.json` 和扩展推荐。Java、Maven、Vue 和 Codex 扩展已安装；本机使用 `D:/jdk/jdk-24.0.2`，Maven 按 pom.xml 的 `release 17` 编译。机器路径仅适用于本机，组员需替换为自己的路径；未修改系统 JAVA_HOME。

1. VS Code 打开整个 Platform 文件夹，等待 Java/Maven 导入完成。
2. 菜单“终端 → 运行任务”，选择“开发：启动前后端”，启动后访问 http://localhost:5173。
3. Java 断点调试：先停止已运行的后端，在“运行和调试”中选择“后端：启动并连接断点调试”，按 F5。配置通过 Maven 启动并连接本机5005端口，保留 Servlet/JSP 所需依赖。
4. Vue 浏览器调试：“前端：启动 Vue 并打开浏览器”。若前端已经运行，先停止对应任务，避免5173端口冲突。
5. 停止任务：在对应终端按 Ctrl+C，或使用“终端 → 终止任务”。停止 Java 附加调试不会自动结束后端，仍需停止对应 Maven 任务。
6. 构建：Ctrl+Shift+B 执行 Java 构建；“终端 → 运行任务 → 构建：Vue 前端”执行前端构建。

推荐使用 Red Hat Java 扩展和 Vue Official。Oracle Java 与 Vetur 也已在本机安装；本项目启动 VS Code 时可用 `--disable-extension oracle.oracle-java --disable-extension octref.vetur` 避免重复语言服务，其他项目的安装不变。

“后端：启动（无需数据库）”用于当前骨架。正式接入数据库后，填写自己的 application-local.yml 并选择“后端：启动（连接本地数据库）”；本次未创建或修改数据库账号、口令、表或业务数据。移动端仍使用 HBuilderX 编译和真机运行，VS Code 可编辑其源码。

验证结果：Java 打包、Vue 构建、前后端启动、API开发代理、Servlet、JSP和JDWP调试握手均已通过。默认骨架的健康接口不检测数据库。

IDEA 直接打开此 Platform 文件夹，并将根 pom.xml 作为 Maven 工程导入。Project SDK、Language Level 和 Maven Runner JRE 建议统一为 JDK 17。Spring Boot 使用内嵌 Tomcat，不需要单独配置外置 Tomcat。

## 工程目录

- backend/：Java 后端，Spring Boot、Spring MVC、MyBatis、Servlet/JSP。
- web/：Vue 3 桌面端，依赖由 npm 管理。
- mobile/：uni-app Vue 3 移动端，使用 HBuilderX 导入。
- database/：建库准备、最终基础表与视图、角色种子及后续增量 SQL。
- .run/：IDEA Maven 运行配置。
- runtime/：本地运行目录。

文档入口见 `docs/README.md`，E-R 图版本分类见 `database/diagrams/README.md`。

以下目录属于可再生成内容，不纳入版本控制，清理后可重新生成：

- `backend/target/`：Maven 编译、测试和打包产物
- `web/node_modules/`：npm 依赖
- `web/dist/`：Vite 构建产物
- `.superpowers/`、`.planning/`：本地任务过程文件

恢复依赖与构建：

```powershell
mvn -pl backend test
cd web
npm ci
npm test
npm run build
```

本机便携 MySQL 8.0.45：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/windows/mysql-start.ps1
powershell -ExecutionPolicy Bypass -File scripts/windows/mysql-status.ps1
powershell -ExecutionPolicy Bypass -File scripts/windows/mysql-stop.ps1
```

默认连接：`127.0.0.1:3306`，业务库 `senzhi`，应用账号 `senzhi_app`。本地用户名和密码位于不会提交到 Git 的 `application-local.yml`。

已经打开的 PowerShell 终端可执行：

```powershell
. .\scripts\windows\dev-env.ps1
```

新终端会自动读取用户环境变量，无需重复执行。

移动端 HBuilderX 5.38：

- 安装目录：`D:\senzhi-tools\HBuilderX\dist\HBuilderX`
- 桌面快捷方式：`HBuilderX 5.38`
- 打开工程时选择当前仓库的 `mobile/` 目录。

设计方案、ER 图、成员分工、接口规范、环境工具汇总、参考数据和资料生成脚本已移到同级的 [项目资料（非代码）](../项目资料（非代码）/)，均保留原文件。

## 启动

在 Platform 根目录运行后端默认骨架模式：

```powershell
mvn -pl backend spring-boot:run
```

另开终端运行桌面端：

```powershell
cd web
npm ci
npm run dev
```

前端地址：http://localhost:5173 。后端健康检查：http://localhost:8080/api/health 。Servlet 示例：/teaching/servlet/echo；JSP 示例：/teaching/jsp。

默认 scaffold 模式不连接数据库。接入实际业务库时，复制 backend/src/main/resources/application-local.example.yml 为同目录 application-local.yml，填写自己的连接信息，在 backend 目录使用 local 配置启动：

```powershell
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

建库后在空库中依次执行 database/schema/01_基础表.sql、02_只读视图.sql、03_基础角色种子.sql，不由后端自动执行。详见 database/README.md 和 backend/README.md。

## 成员1开始开发的位置

- backend/src/main/java/cn/edu/bjfu/senzhi/modules/identity/：账号权限和平台管理。
- backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/：识别任务、结果与业务校验；文件、样本、观察按分工协作。
- backend/src/main/java/cn/edu/bjfu/senzhi/integration/image/：图片识别 API 适配。
- backend/src/main/java/cn/edu/bjfu/senzhi/integration/audio/：动物声音识别 API 适配。
- web/src/views/identity/、web/src/views/recognition/：桌面页面。
- mobile/pages/modules/identity/、mobile/pages/modules/recognition/：移动页面。

图像和声音识别优先由 Java 调用外部 API，不强制依赖 Python。密钥与数据库密码放服务端本地配置，不放前端或提交 Git。

当前工程保留模块入口、健康检查和 Servlet/JSP 示例；成员 3 的文件、样本与观察业务已实现并通过自动化测试。其他模块仍由对应成员继续开发。各子工程的 README 保留具体运行说明。

## 成员 3：文件、样本与观察

`modules/recognition` 已实现文件上传、样本管理、个人观察、批量删除和观察提交的桌面端与移动端骨架。接口合同见 `docs/member3/接口合同.md`，测试边界见 `docs/member3/测试记录.md`，实施计划见 `docs/superpowers/plans/2026-12-01-member3-sample-observation.md`。

启动真实业务前需要：

1. 按 `database/schema` 顺序初始化 MySQL。
2. 由成员 1 写入约定的 Session 键：`senzhi.auth.userId`、`senzhi.auth.organizationId`、`senzhi.auth.roles`。
3. 配置 `backend/src/main/resources/application-local.yml`，不要把该文件提交到 Git。

验证命令：

```powershell
mvn -pl backend test
cd web
npm test
npm run build
cd ..
node mobile/scripts/check-pages.mjs
```
