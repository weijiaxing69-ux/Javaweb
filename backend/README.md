# Java 后端

Spring Boot3.5.16、Spring MVC、MyBatis、MySQL，源码目标 Java17。WAR 支持 JSP，仍可用内嵌 Tomcat 启动。

- Platform 根目录：`mvn -pl backend spring-boot:run`。
- backend 目录：`mvn spring-boot:run`。
- 打包：根目录 `mvn package`。
- 运行：`java -jar backend/target/senzhi-backend-0.1.0-SNAPSHOT.war`。

IDEA 直接运行 main 时需包含 provided 依赖；优先使用 Maven 或附带的 Backend Scaffold 配置。

默认 scaffold 配置不连接数据库，便于先验证工程。加入依赖 Mapper 的业务 Bean 后请切换 local，不要继续使用 scaffold。

## 接入本地数据库

1. 将 resources/application-local.example.yml 复制为同目录 application-local.yml（不提交 Git）。
2. 创建本地数据库和有业务库权限的账号，自行填写连接信息。示例账号 senzhi_app 不会自动创建。
3. 共同设计业务表，手动执行已审核的数据库脚本。启动不自动改表。
4. backend 目录执行 `mvn spring-boot:run -Dspring-boot.run.profiles=local`，或者设置 SPRING_PROFILES_ACTIVE=local。
5. 后续测试实际数据库读写；/api/health 只检测进程，不证明数据库连接成功。

现有知识模块已按 `controller -> service -> mapper -> entity` 分层：请求使用 `dto` 记录类，MyBatis 直接返回实体，Service 组装 `view` 响应；SQL 位于 `src/main/resources/mapper/knowledge/KnowledgeMapper.xml`。教学示例位于 `teaching/`，与业务接口分离。
