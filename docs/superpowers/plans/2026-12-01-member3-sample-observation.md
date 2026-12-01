# 成员 3 文件、样本与观察 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在现有 Platform 骨架中交付一条可运行的文件上传、样本管理、观察创建与提交、桌面端和移动端查询的垂直闭环。

**Architecture:** 成员 3 只在 `modules/recognition` 中实现文件、样本和观察业务；当前用户从成员 1 约定的 Session 属性读取，物种和任务只保存经过数据库外键约束的 ID，不复制其他模块的业务规则。桌面端与移动端复用同一组 REST 接口，上传文件落本地配置目录，数据库只保存服务端存储标识。

**Tech Stack:** Java 17、Spring Boot 3.5.16、Spring MVC、MyBatis 3.0.5、MySQL 8.0.16+、JUnit 5/Mockito、Vue 3.5、Vue Router 4.5、Vite 7、uni-app Vue 3。

**Spec:** `docs/superpowers/specs/2026-12-01-member3-sample-observation-design.md`

## Global Constraints

- JSON 中的业务 ID 必须是字符串；数据库使用 `BIGINT UNSIGNED`。
- 分页参数 `page` 从 1 开始，`pageSize` 默认 20、上限 100。
- 当前操作者只能从 Session 取得，前端传入的用户 ID 不能作为身份。
- Session 合同固定为 `senzhi.auth.userId`、`senzhi.auth.organizationId`、`senzhi.auth.roles`；成员 1 若采用不同键名，必须在编码前同步修改本计划。
- 上传文件最大 20MB；图片允许 JPEG、PNG、WEBP、GIF，音频允许 MP3、WAV；类型按文件内容校验。
- 坐标统一 WGS84；`longitude` 与 `latitude` 必须同时为空或同时存在。
- 视频、识别任务、物种维护、专家复核、任务计划不属于本计划。
- 跨模块数据不得在 `recognition` 中复制 Mapper；物种、任务和识别编号仅作为数据库引用 ID 接收。
- 不提交 `application-local.yml`、真实密码、API 密钥、`target/`、`node_modules/`、`dist/` 或运行时上传文件。
- 当前平台不是 Git 仓库；执行前需用户同意初始化仓库。若未初始化，保留每个任务的验证记录，并跳过 Commit 步骤。
- 当前普通终端是 Java 8 且找不到 Maven，`.vscode/settings.json` 指向的 `D:/jdk/jdk-24.0.2` 和 `D:/maven/apache-maven-3.9.16` 不存在；后端编码前必须恢复 JDK 17 和 Maven 3.9.x。

## Review Focus

- 私有文件或样本被非创建者读取：必须返回 403/404，不能泄露内容或存储路径。
- 相同内容重复创建样本：必须拒绝第二次样本，不能把识别任务或重复上传算作新样本。
- 文件落盘成功但数据库写入失败：必须清理孤立文件，不能留下无法追踪的媒体。
- 观察提交后仍被普通编辑或重复提交：必须返回 409，并由状态条件保证并发安全。
- 批量删除部分失败：必须返回成功数量和每个失败 ID 的原因，不能静默忽略。

---

### Task 0: 恢复构建环境与基线

**Files:**
- Modify: `.vscode/settings.json`
- Modify: `.vscode/tasks.json`
- Verify: `backend/pom.xml`

**Interfaces:**
- Consumes: 现有 Java 17 target、Spring Boot 3.5.16、MyBatis 3.0.5。
- Produces: 可在当前机器重复执行的 `java`、`javac`、`mvn` 命令。

- [x] **Step 1: 检查当前工具链**

Run: `java -version; javac -version; mvn -v`

Expected: Java 17 或更高且 `mvn` 可执行。当前基线会显示 Java 8 且找不到 Maven，因此先修复，不要开始业务编码。

- [x] **Step 2: 安装或定位 JDK 17 与 Maven 3.9.x**

把 JDK 17 和 Maven 3.9.x 放到稳定本地目录，并把 `.vscode/settings.json`、`.vscode/tasks.json` 更新为真实路径；不得把未验证的旧路径继续留在配置中。

- [x] **Step 3: 验证后端基线**

Run: `mvn -pl backend test`

Expected: `BUILD SUCCESS`。

- [x] **Step 4: 验证前端基线**

Run: `cd web; npm run build`

Expected: Vite 输出 `built` 且进程退出码为 0。

- [x] **Step 5: 经用户同意初始化 Git**

Run: `git init; git add .; git commit -m "chore: initialize senzhi platform baseline"`

Expected: 初始提交不包含本地密钥、构建产物、依赖目录或上传文件。

### Task 1: 识别模块身份、错误和 ID 基础

**Files:**
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/common/api/ApiException.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/common/api/ApiExceptionHandler.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/security/CurrentUser.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/security/CurrentUserProvider.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/security/SessionCurrentUserProvider.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/support/IdParser.java`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/common/api/ApiExceptionHandlerTest.java`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/security/SessionCurrentUserProviderTest.java`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/support/IdParserTest.java`

**Interfaces:**

- Consumes: Spring MVC `HttpSession`/`HttpServletRequest`; `ApiResponse<T>`.
- Produces:
  - `record CurrentUser(long userId, Long organizationId, Set<String> roles)`.
  - `interface CurrentUserProvider { CurrentUser currentUser(); }`.
  - `ApiException` with `HttpStatus status`, `String code`, `String message`.
  - `IdParser.require(String raw, String field): Long` and `IdParser.optional(String raw, String field): Long`.

- [x] **Step 1: 写身份和 ID 失败测试**

测试断言：

- 空 Session 调用 `currentUser()` 抛出 `401 UNAUTHORIZED`。
- 合法 Session 返回用户 ID、单位 ID 和角色。
- `IdParser.require("9007199254740993", "fileId")` 精确保留该值。
- `IdParser.require("0", "fileId")` 抛出 `400 INVALID_ID`。
- `IdParser.optional("", "speciesId")` 返回 `null`。

Run: `mvn -pl backend -Dtest=SessionCurrentUserProviderTest,IdParserTest test`

Expected: 编译失败或测试因类型不存在而失败。

- [x] **Step 2: 实现 Session 身份与 ID 解析**

只读取 Global Constraints 中固定的三个 Session 属性；角色集合缺少时使用空集合，用户 ID 缺少时抛出未登录异常。

- [x] **Step 3: 写统一错误响应测试**

使用 MockMvc 断言 `ApiException(403, "FORBIDDEN", "无权访问该文件")` 返回 HTTP 403 和相同 `code/message`，`data` 为 `null`。

- [x] **Step 4: 实现异常处理**

`@RestControllerAdvice` 处理 `ApiException`、参数校验失败、非法 JSON 和数据库完整性异常；成功响应继续使用 `ApiResponse`。

- [x] **Step 5: 运行测试**

Run: `mvn -pl backend -Dtest=ApiExceptionHandlerTest,SessionCurrentUserProviderTest,IdParserTest test`

Expected: 所有测试 PASS。

- [x] **Step 6: Commit**

Run: `git add backend/src/main/java backend/src/test/java; git commit -m "feat: add recognition identity and error foundation"`

### Task 2: 文件存储与上传接口

**Files:**
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/storage/MediaTypeDetector.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/storage/StoredMedia.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/storage/FileStorageService.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/entity/FileRecord.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/entity/FileRelation.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/mapper/FileRecordMapper.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/mapper/FileRelationMapper.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/service/FileRelationService.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/controller/FileController.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/vo/FileInfoVO.java`
- Create: `backend/src/main/resources/mapper/recognition/FileRecordMapper.xml`
- Create: `backend/src/main/resources/mapper/recognition/FileRelationMapper.xml`
- Modify: `backend/src/main/resources/application.yml`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/storage/MediaTypeDetectorTest.java`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/storage/FileStorageServiceTest.java`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/service/FileRelationServiceTest.java`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/controller/FileControllerTest.java`

**Interfaces:**

- Consumes: `CurrentUserProvider.currentUser()`, `FileRecordMapper`, `MultipartFile`.
- Produces:
  - `record StoredMedia(Path path, String mediaType, String sha256, long sizeBytes)`.
  - `FileInfoVO upload(MultipartFile file)`.
  - `FileInfoVO getInfo(long fileId)`.
  - `StoredMedia openContent(long fileId)`.
  - `FileRelationService.link(long fileId, String targetType, long targetId, String usageCode, CurrentUser user): void`.
  - `FileRelationService.unlink(long fileId, String targetType, long targetId, String usageCode, CurrentUser user): void`.

- [x] **Step 1: 写文件类型失败测试**

测试 PNG、JPEG、WEBP、GIF、MP3、WAV 的合法签名；断言把 PNG 改名为 `.mp3` 时必须抛出 `415 UNSUPPORTED_MEDIA_TYPE`。

Run: `mvn -pl backend -Dtest=MediaTypeDetectorTest test`

Expected: 因 `MediaTypeDetector` 不存在而失败。

- [x] **Step 2: 实现内容签名检测**

读取文件头并返回受支持 MIME；未知类型返回 415，不信任浏览器提供的 Content-Type。

- [x] **Step 3: 写文件存储失败测试**

使用 JUnit `@TempDir` 和 Mockito 的 Mapper 断言：

- 成功调用后文件存在，文件名不是原文件名。
- `storage_key` 为相对标识，返回 VO 不含目录路径。
- 计算出的 SHA-256 是 64 位小写十六进制。
- Mapper 插入抛异常时，落盘文件被删除。
- 非上传者读取私有文件返回 403/404。
- `file_relation` 只接受数据库约定白名单中的 `targetType`，非上传者不能关联他人私有文件。

Run: `mvn -pl backend -Dtest=FileStorageServiceTest test`

Expected: 测试因 `FileStorageService` 不存在而失败。

- [x] **Step 4: 实现上传与鉴权读取**

文件写入 `${SENZHI_STORAGE_ROOT:./runtime/uploads}`；先写临时文件并计算摘要，再移动到最终名称并插入数据库，数据库失败时删除最终文件。

- [x] **Step 5: 实现 Controller**

先写 MockMvc 失败测试，验证三条路径、multipart 字段名 `file`、二进制响应不套 JSON。随后实现 `/api/recognition/files`、`/api/recognition/files/{fileId}` 和 `/api/recognition/files/{fileId}/content`；内容接口返回二进制并使用数据库 MIME，严格检查当前用户。

实现 `FileRelationService` 供专家申请、帖子、文章、问题、消息、架次和成果提交调用；多态 `targetType + targetId` 在服务层按白名单校验，不新增跨模块外键。

- [x] **Step 6: 运行文件测试和构建**

Run: `mvn -pl backend -Dtest=MediaTypeDetectorTest,FileStorageServiceTest,FileRelationServiceTest,FileControllerTest test`

Expected: 所有测试 PASS。

- [x] **Step 7: Commit**

Run: `git add backend/src/main backend/src/test; git commit -m "feat: add recognition file storage"`

### Task 3: 样本 CRUD 与批量删除

**Files:**
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/entity/SpeciesSample.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/dto/CreateSampleRequest.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/dto/UpdateSampleRequest.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/dto/SampleQuery.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/dto/BatchIdsRequest.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/vo/BatchDeleteResult.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/vo/SampleVO.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/mapper/SpeciesSampleMapper.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/service/SampleService.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/controller/SampleController.java`
- Create: `backend/src/main/resources/mapper/recognition/SpeciesSampleMapper.xml`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/service/SampleServiceTest.java`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/controller/SampleControllerTest.java`

**Interfaces:**

- Consumes: `FileStorageService`, `FileRecordMapper`, `SpeciesSampleMapper`, `CurrentUser`.
- Produces:
  - `SampleService.create(CreateSampleRequest, CurrentUser): SampleVO`
  - `SampleService.list(SampleQuery, CurrentUser): PageResult<SampleVO>`
  - `SampleService.get(long, CurrentUser): SampleVO`
  - `SampleService.update(long, UpdateSampleRequest, CurrentUser): SampleVO`
  - `SampleService.delete(long, CurrentUser): void`
  - `SampleService.batchDelete(List<Long>, CurrentUser): BatchDeleteResult`

- [x] **Step 1: 写样本权限与去重测试**

断言：

- 非文件上传者不能创建样本，收到 403。
- 同一 `sha256` 已存在样本时再次创建，收到 409。
- `speciesId=null` 允许创建待鉴定样本。
- 非创建者不能读取、编辑或删除。
- `ORG` 可见样本仅返回给同一单位的当前用户，`PUBLIC` 样本仅在审核通过后可见。
- 已关联观察的样本删除失败，并进入批量删除失败列表。

Run: `mvn -pl backend -Dtest=SampleServiceTest,SampleControllerTest test`

Expected: 测试因 `SampleService` 不存在而失败。

- [x] **Step 2: 实现样本创建**

从 `FileRecord` 派生 MIME 和媒体类型，不信任前端 `mediaType`；在事务中写 `species_sample`，默认 `PENDING/PRIVATE`。

同时为 `FileStorageService` 增加内容读取权限测试和实现：上传者始终可以读取；其他用户只有在样本为 `APPROVED + PUBLIC` 时才能读取对应媒体。

- [x] **Step 3: 实现查询与分页**

`SampleQuery` 接受字符串 ID，转换后传给 Mapper；服务端强制 `page >= 1` 且 `1 <= pageSize <= 100`，只查询当前用户可见记录。

- [x] **Step 4: 实现编辑、单条删除和批量删除**

编辑只允许创建者和未审核样本；删除使用 `deleted_at`；批量删除逐项处理并在外层事务中记录每一项结果。

- [x] **Step 5: 实现样本 Controller**

先写 MockMvc 失败测试，断言 6 条路径、分页参数和批量删除响应。再按设计绑定请求，所有 ID 在服务端解析和校验。

- [x] **Step 6: 运行测试**

Run: `mvn -pl backend -Dtest=SampleServiceTest test`

Expected: 所有测试 PASS。

- [x] **Step 7: Commit**

Run: `git add backend/src/main backend/src/test; git commit -m "feat: add sample management"`

### Task 4: 观察 CRUD、关联样本与提交

**Files:**
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/entity/Observation.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/dto/CreateObservationRequest.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/dto/UpdateObservationRequest.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/dto/ObservationQuery.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/vo/ObservationVO.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/mapper/ObservationMapper.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/mapper/ObservationSampleMapper.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/service/ObservationService.java`
- Create: `backend/src/main/java/cn/edu/bjfu/senzhi/modules/recognition/controller/ObservationController.java`
- Create: `backend/src/main/resources/mapper/recognition/ObservationMapper.xml`
- Create: `backend/src/main/resources/mapper/recognition/ObservationSampleMapper.xml`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/service/ObservationServiceTest.java`
- Test: `backend/src/test/java/cn/edu/bjfu/senzhi/modules/recognition/controller/ObservationControllerTest.java`

**Interfaces:**

- Consumes: `CurrentUser`, `SpeciesSampleMapper`, `ObservationMapper`, `ObservationSampleMapper`.
- Produces:
  - `ObservationService.create(CreateObservationRequest, CurrentUser): ObservationVO`
  - `ObservationService.list(ObservationQuery, CurrentUser): PageResult<ObservationVO>`
  - `ObservationService.get(long, CurrentUser): ObservationVO`
  - `ObservationService.update(long, UpdateObservationRequest, CurrentUser): ObservationVO`
  - `ObservationService.submit(long, CurrentUser): ObservationVO`
  - `ObservationService.delete(long, CurrentUser): void`
  - `ObservationService.batchDelete(List<Long>, CurrentUser): BatchDeleteResult`

- [ ] **Step 1: 写经纬度和状态失败测试**

断言：

- 只有经度或只有纬度时返回 400。
- 经度 181 或纬度 91 返回 400。
- 非记录人读取、编辑、删除或提交返回 403/404。
- `ORG` 可见观察只对同单位当前用户可见，`PUBLIC` 观察仅对审核通过记录可见。
- 已提交记录普通编辑返回 409。
- 重复提交返回 409。
- 无样本且无暂定名称/描述时提交返回 400。
- 有权样本被关联，非有权样本被拒绝。

Run: `mvn -pl backend -Dtest=ObservationServiceTest,ObservationControllerTest test`

Expected: 测试因 `ObservationService` 不存在而失败。

- [ ] **Step 2: 实现创建和样本关联**

要求 `observedAt`、`habitat`、`locationSource` 合法；创建 `DRAFT`，在事务中插入 `observation` 与 `observation_sample`。

- [ ] **Step 3: 实现查询、编辑和提交**

服务端按当前用户过滤；编辑仅允许 `DRAFT` 或 `RETURNED`，提交使用带期望状态的更新语句，并发冲突返回 409。

- [ ] **Step 4: 实现删除和批量删除**

只允许记录人删除本人观察；已提交或审核完成的记录拒绝普通删除；返回逐项失败原因。

- [ ] **Step 5: 实现观察 Controller**

先写 MockMvc 失败测试，断言 7 条路径、提交动作和错误状态。再按设计实现，统一解析 ID 和分页参数。

- [ ] **Step 6: 运行测试**

Run: `mvn -pl backend -Dtest=ObservationServiceTest test`

Expected: 所有测试 PASS。

- [ ] **Step 7: Commit**

Run: `git add backend/src/main backend/src/test; git commit -m "feat: add observation lifecycle"`

### Task 5: 桌面端样本页面与接口封装

**Files:**
- Modify: `web/package.json`
- Create: `web/src/api/recognition/files.js`
- Create: `web/src/api/recognition/samples.js`
- Create: `web/src/api/recognition/index.test.js`
- Create: `web/src/views/recognition/SamplesListView.vue`
- Create: `web/src/views/recognition/SampleDetailView.vue`
- Create: `web/src/views/recognition/SampleFormView.vue`
- Modify: `web/src/views/recognition/IndexView.vue`
- Modify: `web/src/router/index.js`

**Interfaces:**

- Consumes: Task 2-3 REST contracts; `web/src/api/http.js`。
- Produces: `/recognition/samples`、`/recognition/samples/:sampleId`、`/recognition/samples/new`、`/recognition/samples/:sampleId/edit`。

- [ ] **Step 1: 添加 Vitest 并写请求封装失败测试**

测试断言：

- 上传使用 `multipart/form-data`，不手动设置 boundary。
- 查询参数保留字符串 `speciesId`。
- 批量删除发送 `{ ids: ["9007199254740993"] }`。

Run: `cd web; npm install; npm test -- --run`

Expected: 测试因 API 文件不存在而失败。

- [ ] **Step 2: 实现 `files.js` 与 `samples.js`**

只封装请求，不复制后端权限逻辑；所有 ID 保持字符串。

- [ ] **Step 3: 实现样本列表与详情**

列表提供查询、分页、全选本页、已选数量、批量删除、空数据提示；详情用受保护的内容 URL 展示图片或播放音频。

- [ ] **Step 4: 实现样本新建与编辑**

新建先上传文件再创建样本；待鉴定允许不选物种；失败时保留表单并显示服务端 message。

- [ ] **Step 5: 注册路由并更新模块入口**

模块入口链接样本、观察和识别历史；识别历史链接留给成员 1。

- [ ] **Step 6: 运行测试与构建**

Run: `cd web; npm test -- --run; npm run build`

Expected: Vitest 全部 PASS，Vite 输出 `built`。

- [ ] **Step 7: Commit**

Run: `git add web; git commit -m "feat: add desktop sample workflow"`

### Task 6: 桌面端观察页面

**Files:**
- Create: `web/src/api/recognition/observations.js`
- Create: `web/src/views/recognition/ObservationsListView.vue`
- Create: `web/src/views/recognition/ObservationDetailView.vue`
- Create: `web/src/views/recognition/ObservationFormView.vue`
- Modify: `web/src/router/index.js`

**Interfaces:**

- Consumes: Task 4 REST contracts; Task 5 的样本选择与媒体展示方式。
- Produces: 观察列表、详情、新建、编辑和提交页面。

- [ ] **Step 1: 写观察请求失败测试**

断言提交调用 `POST /api/recognition/observations/{id}/submit`，经纬度空字符串转换为 `null`，样本 ID 保持字符串数组。

Run: `cd web; npm test -- --run`

Expected: 新测试失败。

- [ ] **Step 2: 实现观察请求封装**

集中转换空字符串、分页参数和日期范围，不把错误吞掉。

- [ ] **Step 3: 实现列表和详情**

展开显示状态、时间、生境、位置来源、样本媒体；只有 `DRAFT/RETURNED` 显示编辑和提交。

- [ ] **Step 4: 实现新建和编辑**

支持选择本人样本、待鉴定名称、经纬度成对校验、可见范围和错误提示；提交后跳转详情。

- [ ] **Step 5: 验证**

Run: `cd web; npm test -- --run; npm run build`

Expected: 所有测试 PASS，构建退出码为 0。

- [ ] **Step 6: Commit**

Run: `git add web; git commit -m "feat: add desktop observation workflow"`

### Task 7: 移动端样本与观察页面

**Files:**
- Create: `mobile/services/recognition/files.js`
- Create: `mobile/services/recognition/samples.js`
- Create: `mobile/services/recognition/observations.js`
- Create: `mobile/scripts/check-pages.mjs`
- Create: `mobile/pages/modules/recognition/samples/list.vue`
- Create: `mobile/pages/modules/recognition/samples/detail.vue`
- Create: `mobile/pages/modules/recognition/samples/create.vue`
- Create: `mobile/pages/modules/recognition/samples/edit.vue`
- Create: `mobile/pages/modules/recognition/observations/list.vue`
- Create: `mobile/pages/modules/recognition/observations/detail.vue`
- Create: `mobile/pages/modules/recognition/observations/create.vue`
- Create: `mobile/pages/modules/recognition/observations/edit.vue`
- Modify: `mobile/pages/modules/recognition/index.vue`
- Modify: `mobile/pages.json`

**Interfaces:**

- Consumes: Task 2-4 REST contracts; `mobile/services/request.js`。
- Produces: 八个可在 HBuilderX 打开的成员 3 页面及集中 API 封装。

- [ ] **Step 1: 写页面清单检查**

`check-pages.mjs` 读取 `pages.json`，断言八个页面都已登记且对应 `.vue` 文件存在；缺失时以非零码退出。

Run: `node mobile/scripts/check-pages.mjs`

Expected: 在页面尚未创建时失败并列出缺失项。

- [ ] **Step 2: 实现移动请求封装**

图片/音频上传使用 `uni.uploadFile`，业务 JSON 使用统一 `request`；API 地址只来自 `mobile/config/env.js`。

- [ ] **Step 3: 实现样本页面**

列表卡片支持分页、筛选和批量选择；详情展示媒体；新建/编辑支持拍摄或选择文件。

- [ ] **Step 4: 实现观察页面**

新建/编辑校验经纬度成对、允许待鉴定、选择本人样本；详情按状态显示提交按钮。

- [ ] **Step 5: 登记页面并验证**

Run: `node mobile/scripts/check-pages.mjs`

Expected: 输出 `8 recognition pages verified`，退出码为 0。

- [ ] **Step 6: HBuilderX 真机/模拟器验证**

至少验证页面进入、上传失败提示和登录失效提示；截图或测试记录保存到组内测试材料，不提交运行时上传文件。

- [ ] **Step 7: Commit**

Run: `git add mobile; git commit -m "feat: add mobile sample and observation workflow"`

### Task 8: 全链路验证与交接

**Files:**
- Create: `docs/member3/接口合同.md`
- Create: `docs/member3/测试记录.md`
- Modify: `README.md`

**Interfaces:**

- Consumes: Task 1-7 的实现和成员 1/2 提供的 Session/物种接口。
- Produces: 可复现的成员 3 演示步骤、失败样例和未完成依赖清单。

- [ ] **Step 1: 文档化真实接口合同**

逐一记录上传、文件读取、样本 6 条路径、观察 7 条路径的请求、响应、权限和失败状态；标为“已实现/已联调”，未联调不得标完成。

- [ ] **Step 2: 运行完整后端验证**

Run: `mvn -pl backend test; mvn -pl backend package`

Expected: 测试和打包均为 `BUILD SUCCESS`。

- [ ] **Step 3: 运行桌面端验证**

Run: `cd web; npm test -- --run; npm run build`

Expected: 所有测试 PASS，Vite 输出 `built`。

- [ ] **Step 4: 运行移动端结构验证**

Run: `node mobile/scripts/check-pages.mjs`

Expected: 八个页面全部存在并已登记。

- [ ] **Step 5: 使用 MySQL 8.0.16+ 执行演示**

按 `database/schema/01_基础表.sql`、`02_只读视图.sql`、`03_基础角色种子.sql` 顺序在空库执行，再启动 local profile。验证：

- 上传图片和音频后数据库有文件元数据。
- 同一文件不能创建两个样本。
- 待鉴定样本可保存。
- 创建观察、关联样本、提交后状态为 `SUBMITTED`。
- 非本人 Session 无法读取私有文件和记录。

- [ ] **Step 6: 记录外部阻塞**

如果成员 1 的 Session 或成员 2 的物种查询仍未实现，把对应接口标为“未联调”，附失败响应和所需合同，不得用临时安全旁路冒充完成。

- [ ] **Step 7: Commit**

Run: `git add docs README.md; git commit -m "docs: record member three API and verification"`

