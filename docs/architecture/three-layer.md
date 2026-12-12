# 三层架构约定

项目后端按成员6分支采用的 Controller、Service、Mapper 三层组织。分层是依赖方向和职责边界，不是把所有功能搬进同一套类。

```text
桌面 / 小程序 View
        │ 调用模块 API
        ▼
Web API adapter / Mobile service
        │ HTTP + JSON + Session Cookie
        ▼
Controller：HTTP 参数、DTO 校验、身份/CSRF、响应码
        ▼
Service：业务规则、权限范围、事务、跨模块协作
        ▼
Mapper + MyBatis XML：SQL、行锁、对象映射
        ▼
MySQL
```

Controller 不注入 Mapper、不拼 SQL，也不实现业务状态转换。Service 不处理 HTTP 响应，不把数据库查询移进页面；外部图像、音频和地图 SDK 通过 integration adapter 接入。Mapper/XML 是 SQL 的唯一归属。DTO 表示请求，Entity 表示持久化对象，VO 表示响应。

前端对应为 View → `web/src/api/<module>` → 公共 `api/http.js`；小程序对应为 Page → `mobile/services/<module>` → 公共请求层。页面不直接调用 `fetch`、`uni.request` 或 SQL。

## 模块边界

- `identity`：Controller、AuthService/AdminService、MyBatis Mapper；共享 Session 和角色授权由 `common/security` 提供。
- `recognition`：识别、文件、样本和观察 Controller → Recognition/Observation/Sample Service → MyBatis Mapper；百度、BirdNET 位于 `integration/image`、`integration/audio`。
- `knowledge`、`community`：各自 Controller → Service → Mapper/XML。
- `fieldwork`：单位/区域/任务 Controller → Fieldwork/Task/Assignment Service → FieldworkMapper。
- `execution`：计划/执行 Controller → PlanDraft/Publication/Execution Service → Mapper；通过 ports/adapter 使用 fieldwork 的授权上下文，不绕过 FieldworkService 改任务状态。
- `system` 健康检查是只读探针，不需要额外 Service 或 Mapper。

## 地图与坐标

高德 JSAPI 属于前端 integration 层：View 调用 `web/src/integrations/amap.js` 加载器；不在 Controller 中加载地图。高德地图使用 GCJ-02，计划 API、数据库和现场 GPS 使用 WGS84。转换仅发生在地图显示/点击的边界，传入后端的 GeoJSON 始终是 WGS84，JTS 边界校验和到点距离计算仍处于 Service 层。

本机 Web JSAPI 配置在被 Git 忽略的 `web/.env.local`。高德控制台需限制 Key 的 Web 域名白名单；该 Key 会进入浏览器运行时，因此它是受域名白名单保护的客户端 Key，不可将服务端高德 REST Key 放在前端。

## 检查

`LayerArchitectureTest` 阻止模块 Controller 直接依赖 Mapper、SQL 注解或 JDBC 会话。前端构建负责检查页面与 API adapter 的模块导入和 Vue 编译；后端测试负责验证 Java 分层边界和业务行为。
