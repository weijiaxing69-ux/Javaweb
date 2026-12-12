# 森知平台开发工程

## 使用 VS Code 开发

本机配置使用 JDK17、Maven3.9.9 和 Node24。实际路径保存在被忽略的 `runtime/dev-tools.local.json`，启动脚本只设置当前进程环境。VS Code 任务已接入 `scripts/dev/`；其他组员按自己的工具安装位置配置，源码目标仍为 Java17。成员6阶段记录见[第一阶段说明](docs/execution/stage-1.md)、[第二阶段说明](docs/execution/stage-2.md)和[第三阶段说明](docs/execution/stage-3.md)。

1. VS Code 打开整个 Platform 文件夹，等待 Java/Maven 导入完成。
2. 菜单“终端 → 运行任务”，选择“开发：启动前后端”，启动后访问 http://localhost:5173。
3. Java 断点调试：先停止已运行的后端，在“运行和调试”中选择“后端：启动并连接断点调试”，按 F5。配置通过 Maven 启动并连接本机5005端口，保留 Servlet/JSP 所需依赖。
4. Vue 浏览器调试：“前端：启动 Vue 并打开浏览器”。若前端已经运行，先停止对应任务，避免5173端口冲突。
5. 停止任务：在对应终端按 Ctrl+C，或使用“终端 → 终止任务”。停止 Java 附加调试不会自动结束后端，仍需停止对应 Maven 任务。
6. 构建：Ctrl+Shift+B 执行 Java 构建；“终端 → 运行任务 → 构建：Vue 前端”执行前端构建。

推荐使用 Red Hat Java 扩展和 Vue Official。Oracle Java 与 Vetur 也已在本机安装；本项目启动 VS Code 时可用 `--disable-extension oracle.oracle-java --disable-extension octref.vetur` 避免重复语言服务，其他项目的安装不变。

“后端：启动（无需数据库）”保留骨架模式；“开发：启动前后端”现采用 local 配置。成员6的独立开发库位于 127.0.0.1:3307，库名 senzhi_member6，已导入基础表、视图和角色；本地连接配置不提交 Git。移动端采用微信小程序，仍需配置实际 AppID 并验证会话、定位与上传。

验证范围和结果以 docs/execution/verification.json 为准。默认健康接口只检测进程；显式启用 `-DatabaseChecks` 会运行数据库读写事务集成检查，测试夹具在事务结束时回滚。

成员6功能1–3包含计划发布、无人机巡查与架次记录、现场执行/GPS到点核验及例外处理。明日汇报的本地演示数据、启动方式和演示顺序见[成员6功能1–3演示说明](docs/execution/member6-demo.md)；演示适配器仅在明确启用 `local,member6-demo` 时生效。

IDEA 直接打开此 Platform 文件夹，并将根 pom.xml 作为 Maven 工程导入。Project SDK、Language Level 和 Maven Runner JRE 建议统一为 JDK 17。Spring Boot 使用内嵌 Tomcat，不需要单独配置外置 Tomcat。

成员6功能1–3实现和构建记录见[阶段6记录](docs/execution/stage-6.md)。明日汇报的本地演示数据、启动方式和演示顺序见[成员6功能1–3演示说明](docs/execution/member6-demo.md)；演示适配器仅在明确启用 `local,member6-demo` 时生效。

## 工程目录

- backend/：Java 后端，Spring Boot、Spring MVC、MyBatis、Servlet/JSP。
- web/：Vue 3 桌面端，依赖由 npm 管理。
- mobile/：uni-app Vue 3 移动端，使用 HBuilderX 导入。
- database/：建库准备、最终基础表与视图、角色种子及后续增量 SQL。
- .run/：IDEA Maven 运行配置。
- runtime/：本地运行目录。

设计方案、成员分工、接口规范与环境工具汇总位于同级的 [森知平台最终设计方案](../森知平台最终设计方案/)。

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

当前工程是开发骨架，已有模块入口、健康检查和 Servlet/JSP 示例；设计资料不代表业务已实现。本次仅整理文件，未重新验证全工程构建或启动。各子工程的 README 保留具体运行说明。
