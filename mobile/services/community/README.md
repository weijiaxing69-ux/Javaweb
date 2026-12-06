# 社区与专家服务

社区模块移动端服务层，复用 `services/http.js` 的 `request` 共享封装（Cookie / CSRF / 401 统一处理）。

- `index.js`：社区模块全部 API 封装（帖子、评论、点赞、举报、审核、专家申请、专家目录、专家问答、专业复核、批量删除）。
- 页面位于 `mobile/pages/modules/community/`，通过 `../../../../services/community/index.js` 引入。
