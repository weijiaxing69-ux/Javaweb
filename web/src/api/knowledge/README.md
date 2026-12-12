# 物种图鉴与知识服务 API

统一封装 `api/knowledge/index.js`：

- `knowledge(path, options)`：请求 `/api/knowledge`，自动携带 Session Cookie 与 CSRF 头。
- `write(path, method, body)`：写请求封装，`method` 为 `POST`/`PATCH`/`PUT`/`DELETE`。
- `resetKnowledgeSession()`：清空本地 CSRF 缓存（平台退出登录或 Session 失效时调用）。

知识模块共用平台登录，不提供独立账号、登录或退出接口。先从平台登录后，`knowledge()` 复用同一 `JSESSIONID`、当前用户和 `api/http.js` 的 CSRF 管理；模块不保存另一份身份状态。

主要接口：

| 领域 | 接口 |
| --- | --- |
| 会话 | `GET /api/knowledge/session`（读取平台当前用户） |
| 分类 | `GET /taxa`、`GET /taxa/tree`、`GET /taxa/{id}`、`POST /taxa`、`PATCH /taxa/{id}`、`DELETE /taxa/{id}` |
| 物种 | `GET /species`、`GET /species/options`、`GET /species/resolve`、`GET /species/{id}`、`GET /species/{id}/image`、`POST /species`、`PATCH /species/{id}`、`DELETE /species/{id}` |
| 科普 | `GET /articles`、`GET /articles/{id}`、`POST /articles`、`PATCH /articles/{id}`、`POST /articles/{id}/submit`、`DELETE /articles/{id}` |
| 收藏 | `GET /favorites`、`PUT /favorites/{speciesId}`、`DELETE /favorites/{speciesId}` |
| 知识关系 | `GET /relations`、`POST /relations`、`PATCH /relations/{id}`、`DELETE /relations/{id}` |
| 知识节点 | `GET /entities`、`POST /entities`、`PATCH /entities/{id}`、`DELETE /entities/{id}` |
| 知识关系图 | `GET /species/{id}/graph` |
| 知道问答 | `GET/POST /chat-sessions`、`GET/PATCH/DELETE /chat-sessions/{id}`、`GET/POST /chat-sessions/{id}/messages` |
| 专家求助 | `POST /chat-sessions/{id}/expert-questions`、`GET /expert-questions`、`GET /expert-questions/{id}`、`POST /expert-questions/{id}/accept`、`POST /expert-questions/{id}/reply` |
| 批量删除 | `POST /batch-delete`，`resource` 为 `taxa`/`species`/`articles`/`relations`/`favorites`/`chat-sessions` |

响应统一为 `{ code, message, data }`；列表数据为 `{ items, total, page, pageSize }`。

内容编辑的 `PATCH` 提交完整表单；物种/知识关系审核只提交 `{ reviewStatus }`，问答会话改名只提交 `{ title }`。
