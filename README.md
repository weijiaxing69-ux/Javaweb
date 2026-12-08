# 森知平台 · 成员2知识模块（精简版）

本目录只保留成员2负责的 **物种图鉴与知识服务**，以及该模块运行所需的公共层、数据库脚本和课程知识点示例。

完整六人协作代码仍在 Git 分支 `feature/member2-knowledge`；清理前移出的其他成员模块位于同级目录 `../代码_其他成员模块_备份/`，需要时可以恢复。

## 保留内容

```text
backend/
  src/main/java/cn/edu/bjfu/senzhi/
    SenzhiApplication.java        启动类
    common/api/                   统一响应与异常
    common/audit/                 操作日志
    common/security/              登录、Session、CSRF
    modules/knowledge/            成员2知识模块
    modules/system/               健康检查
    teaching/                     Servlet/JSP/JDBC/AOP 课程示例
  src/main/resources/
    application*.yml              配置
    static/species-images/        30 个真实物种图片
  src/main/webapp/WEB-INF/jsp/    JSP 示例页面
web/                              Vue 3 桌面端（知识模块页面）
mobile/                           uni-app 移动端（知识模块页面）
database/                         建库、基础表、视图、角色、知识演示数据
```

## 知识模块分层

```text
controller  KnowledgeController      接收强类型请求、校验 Session/CSRF
service     KnowledgeService         分类、物种、文章、关系、收藏的业务规则
            GraphService             知识节点与关系图
            ChatService              知道问答会话、消息与引用
            KnowledgeAudit           业务快照与操作审计
            KnowledgeSupport         分页、校验、图片与时间格式
mapper      KnowledgeMapper          MyBatis 接口，参数/返回值都是实体
entity      Taxon/Species/Article…   与数据库表一一对应
dto         *Request/*Query          请求参数
view        *View/PageResult         前端响应，主键统一为字符串
resources/mapper/knowledge/KnowledgeMapper.xml  强类型 SQL
```

一次请求的调用链是：`Controller -> Service -> KnowledgeMapper -> MySQL`。
Service 不接收或返回 `Map<String,Object>`；JSON 与 Java 类之间的转换由 Spring/Jackson 完成。

## 环境

- JDK 17+
- Maven 3.9+
- MySQL 8.0
- Node.js 22.12+（桌面端）
- HBuilderX（移动端真机/小程序打包，可选）

## 数据库

```powershell
mysql -uroot -p < database/bootstrap/000_create_database.sql
```

在空库 `senzhi` 中依次执行：

```text
database/schema/01_基础表.sql
database/schema/02_只读视图.sql
database/schema/03_基础角色种子.sql
database/seeds/06_knowledge_demo.sql
```

说明：

- `01_基础表.sql` 包含平台全部基础表；知识模块直接使用其中的分类、物种、文章、知识节点、关系、收藏、问答等表。
- `03_基础角色种子.sql` 只创建角色，不创建用户和密码；演示账号使用本机已有账号，或按课程初始化流程创建超级管理员。
- `06_knowledge_demo.sql` 是成员2演示数据，要求库中已有可用的维护人账号。

## 启动后端

复制配置模板并填写本机数据库口令：

```powershell
Copy-Item backend/src/main/resources/application-local.example.yml backend/src/main/resources/application-local.yml
```

`application-local.yml` 已被 Git 忽略，不要提交真实口令。本地配置中的 `senzhi.platform.enabled` 与 `senzhi.knowledge.enabled` 都必须为 `true`（旧配置里的 `senzhi.fieldwork.enabled` 已改名为 `senzhi.platform.enabled`）。启动：

```powershell
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

后端地址：http://127.0.0.1:8080 。健康检查：`/api/health`。

## 启动桌面端

```powershell
cd web
npm ci
npm run dev
```

访问 http://127.0.0.1:5173 ，知识模块入口为 `/knowledge`。

## 移动端

```powershell
cd mobile
npm ci
npm run dev:h5
```

H5 默认代理到 `http://127.0.0.1:8080`，可用 `SENZHI_MOBILE_BACKEND` 修改。页面入口为 `pages/modules/knowledge/index`。

## 课程知识点示例

- Servlet：`/teaching/servlet/echo`
- JSP 动态列表与编辑：`/teaching/jsp`
- JDBC 独立查询：`/teaching/jdbc`
- AOP 统计：显示在 `/teaching/jsp` 页面

## 说明

`teaching` 示例不登录、数据保存在 application 作用域，默认只绑定 `127.0.0.1`，仅用于课堂演示，不是业务接口。正式知识模块使用 Session、CSRF、角色校验和数据库审计。
