# 物种图鉴与知识服务（移动端）

`services/knowledge/index.js` 封装 `/api/knowledge` 请求，复用 `services/http.js` 的 Cookie、CSRF 与错误处理。

移动端页面 `pages/modules/knowledge/index.vue` 提供：

- 登录/退出知识服务，并在登录区保存电脑局域网后端地址；
- 物种图鉴搜索、详情、本地物种图片展示与收藏；
- 科普文章列表与阅读；
- 知道问答会话创建、提问与引用展示；
- 专家/管理员维护入口：物种与文章编辑、待审审核、关系维护、知识节点创建、专家问题受理与答复。

接口与桌面端一致，详见 `web/src/api/knowledge/README.md`。
