# 成员 3：文件、样本与观察垂直闭环设计

本设计与实施均以 `Platform` 工程根目录为基准。

## 目标

在现有 `Platform` 骨架中完成一条可运行、可测试、可继续联调的业务链：

1. 登录用户上传图片或音频。
2. 系统保存文件元数据和服务端文件，不向前端暴露真实存储路径。
3. 用户用已上传文件创建样本，图片或音频同一内容不重复计数。
4. 用户创建观察记录，关联本人有权限的样本，可选关联物种、任务和现场点位。
5. 用户提交观察，系统校验必填内容、样本归属和当前状态。
6. 用户在桌面端和移动端查询、筛选、分页、查看样本与观察。

本阶段优先保证保存到数据库、服务端权限有效、状态正确、错误可解释，不追求一次完成所有扩展功能。

## 已选方案

采用“先完成垂直闭环”的方案：

- 先做文件上传、样本、观察和桌面/移动查询。
- 识别任务与供应商适配继续由成员 1 负责。
- 物种、任务、专家复核通过明确的服务合同接入，不复制其他模块的数据表。

未采用：

- 先写全部后端再接页面：缺少端到端反馈，接口错误暴露较晚。
- 先做纯前端模拟：无法验证文件权限、数据库状态和跨模块归属。

## 范围

### 本阶段负责

- 后端 `modules/recognition` 中成员 3 的文件、样本、观察部分。
- `file_record`、`file_relation`、`species_sample`、`observation`、`observation_sample` 五张表。
- 文件上传、信息查询、内容读取。
- 样本新增、查询、编辑、单条删除、批量删除。
- 观察新增、查询、编辑、提交、单条删除、批量删除。
- 桌面端与移动端对应页面和请求封装。
- 服务端测试、构建验证和接口合同说明。

### 不负责

- `identify_task`、`identify_result`、图像识别、声音辨识和供应商 API。
- 物种和分类的维护；只通过成员 2 的查询合同使用 `speciesId`。
- 专家申请、问题答复和复核结论；只向成员 4 提供待复核对象。
- 任务基础数据、计划版本和执行记录；只通过成员 5、6 的合同读取和校验。
- 登录、Session、角色授权的底层实现；本模块读取成员 1 提供的当前用户上下文。
- 专家判断、内容审核和任务验收。

## 关键流程

### 上传

1. 用户从 Session 取得当前身份。
2. 接收 `multipart/form-data` 的 `file`。
3. 根据文件内容和扩展名验证图片或音频类型，并执行大小限制。
4. 计算 SHA-256，使用服务端生成的文件名存入配置目录。
5. 写入 `file_record`，返回 `fileId`、媒体类型、大小和原文件名。

### 创建样本

1. 校验当前用户对 `fileId` 的读取权限。
2. 校验同一文件最多对应一份样本。
3. 图片或音频内容摘要已存在样本时拒绝重复创建，不泄露其他用户的私有样本 ID。
4. `speciesId` 可空；空值表示待鉴定。
5. 写入 `species_sample`；需要时写入业务附件关联。
6. 默认 `reviewStatus=PENDING`、`visibility=PRIVATE`。

### 创建或编辑观察

1. 操作者只从 Session 取得。
2. 只能编辑本人的 `DRAFT` 或 `RETURNED` 观察。
3. 样本必须属于当前用户，或已对当前用户公开。
4. 物种、任务、执行、点位和架次编号只表示引用，不能授予访问权限。
5. 经纬度必须成对出现，经度范围 `[-180,180]`，纬度范围 `[-90,90]`。
6. 新建写 `DRAFT`；提交后写 `SUBMITTED`，提交后不得通过普通编辑接口修改内容。

### 提交观察

- 至少关联一个样本，或填写暂定名称及文字描述。
- 再次校验当前用户、样本、状态和引用数据权限。
- 只允许 `DRAFT` 或 `RETURNED` 转为 `SUBMITTED`。
- 重复提交返回状态冲突。

## 后端接口合同

统一使用 `ApiResponse`、`PageResult`，业务 ID 在 JSON 中按字符串返回。

### 文件

| 方法 | 路径 | 用途 |
|---|---|---|
| POST | `/api/recognition/files` | 上传文件 |
| GET | `/api/recognition/files/{fileId}` | 查询允许公开的文件元数据 |
| GET | `/api/recognition/files/{fileId}/content` | 鉴权后读取二进制内容 |

### 样本

| 方法 | 路径 | 用途 |
|---|---|---|
| GET | `/api/recognition/samples` | 分页、筛选本人可见样本 |
| GET | `/api/recognition/samples/{sampleId}` | 样本详情 |
| POST | `/api/recognition/samples` | 从已上传文件创建样本 |
| PATCH | `/api/recognition/samples/{sampleId}` | 修改样本物种、时间、单位区域和可见性 |
| DELETE | `/api/recognition/samples/{sampleId}` | 受控逻辑删除 |
| POST | `/api/recognition/samples/batch-delete` | 批量逻辑删除并返回失败项 |

列表筛选至少支持：`speciesId`、`mediaType`、`reviewStatus`、`unidentifiedOnly`、`page`、`pageSize`。

### 观察

| 方法 | 路径 | 用途 |
|---|---|---|
| GET | `/api/recognition/observations` | 分页、筛选本人可见观察 |
| GET | `/api/recognition/observations/{observationId}` | 观察详情 |
| POST | `/api/recognition/observations` | 新建观察草稿 |
| PATCH | `/api/recognition/observations/{observationId}` | 修改草稿或退回观察 |
| POST | `/api/recognition/observations/{observationId}/submit` | 提交观察 |
| DELETE | `/api/recognition/observations/{observationId}` | 受控逻辑删除 |
| POST | `/api/recognition/observations/batch-delete` | 批量逻辑删除并返回失败项 |

列表筛选至少支持：`status`、`speciesId`、`observedFrom`、`observedTo`、`page`、`pageSize`。

## 权限与可见性

- 当前用户由模块内 `CurrentUserProvider` 从 Session 读取；前端传入的用户编号不能作为身份。
- 私有文件和样本只允许上传者/创建者读取；公开样本仅允许读取审核通过的数据。
- 私有观察只允许记录人读取；单位可见观察需要与当前用户单位一致。
- 专家、单位管理者和系统管理员后续通过明确的服务合同获得扩展数据范围，不在 Controller 中硬编码角色旁路。
- 编辑、删除、提交均再次在服务端校验归属和状态。

## 跨成员合同

| 使用方 | 提供方 | 需要的合同 |
|---|---|---|
| 文件、样本、观察 | 成员 1 | 当前用户 ID、角色、所属单位和 Session 失效判断 |
| 样本、观察 | 成员 2 | 按 ID 查询有效物种及展示名称 |
| 观察 | 成员 1 | 识别任务归属、结果来源校验；识别成功不自动增加样本 |
| 观察 | 成员 5、6 | 任务、执行、计划和点位归属校验 |
| 专家复核 | 成员 4 | 观察详情、样本和媒体读取；复核另表保存 |
| 现场采集 | 成员 6 | 创建观察、关联点位和执行批次的服务方法 |

在本模块没有拿到对应实现前，使用只读端口或明确的临时校验，不在 `recognition` 中复制其他模块的 Mapper 和业务状态。

## 错误约定

- `400`：参数格式错误、经纬度不完整。
- `401`：Session 不存在或已失效。
- `403`：文件、样本、观察不属于当前用户或数据范围不足。
- `404`：对象不存在或当前用户无权知道其存在。
- `409`：重复样本、重复提交、当前状态不允许编辑或删除。
- `413`：文件超过大小上限。
- `415`：图片或音频类型不受支持。

## 桌面端页面

- `/recognition`：模块入口，提供样本、观察和识别历史入口。
- `/recognition/samples`：列表、筛选、分页、复选和批量删除。
- `/recognition/samples/:sampleId`：图片/音频预览及样本信息。
- `/recognition/samples/new`：上传文件并创建样本。
- `/recognition/samples/:sampleId/edit`：编辑样本。
- `/recognition/observations`：观察列表和状态筛选。
- `/recognition/observations/:observationId`：观察详情、样本和提交按钮。
- `/recognition/observations/new`：新建观察。
- `/recognition/observations/:observationId/edit`：编辑草稿或退回观察。

页面必须提供空数据提示、提交失败原因、上传进度/状态和按权限禁用操作。

## 移动端页面

- 样本列表、详情、新建和编辑。
- 观察列表、详情、新建、编辑和提交。
- 图片预览、音频播放、拍摄/选图入口作为可替换的 uni-app 文件选择能力。
- 页面登记到 `mobile/pages.json`，请求集中在 `mobile/services/recognition/`。

## 测试策略

先写失败测试，再写生产代码。

后端至少覆盖：

- 文件类型、大小、摘要和生成文件名。
- 非文件所有者不能创建样本或读取私有内容。
- 相同内容不能重复创建样本。
- 待鉴定样本允许 `speciesId=null`。
- 观察经纬度成对校验和范围校验。
- 非本人观察不能查看、编辑、删除或提交。
- 已提交观察不能普通编辑或重复提交。
- 批量删除分别返回成功和失败对象。

验证命令：

```powershell
mvn -pl backend test
mvn -pl backend package
cd web
npm run build
```

真实数据库和真机联调在成员 1 提供 Session、成员 2 提供物种查询后执行；在此之前不宣称业务接口已经可验收。

## 交付边界与已知阻塞

- 当前 `Platform` 不是 Git 仓库，本次修改只能直接保存在工作目录，无法提供提交历史。
- 登录 Session 尚未实现，真实接口在当前骨架中会返回未登录；自动化测试使用 Session 测试替身。
- 物种查询、识别任务查询、任务计划和专家复核尚未实现，先保留端口和错误边界。
- 全部完成后仍需全组端到端联调，才能满足课程设计验收标准。

