# Vue 桌面端（成员2知识模块）

本目录只保留知识模块页面。首次运行：

```powershell
npm ci
npm run dev
```

访问 http://localhost:5173 ，进入 `/knowledge`。

## 路由

- `/`：模块首页
- `/knowledge`：知识模块概览
- `/knowledge/taxa`：分类树
- `/knowledge/species`：物种图鉴
- `/knowledge/articles`：科普文章
- `/knowledge/favorites`：我的收藏
- `/knowledge/relations`：知识关系
- `/knowledge/entities`：知识节点（专家/管理员）
- `/knowledge/chat`：知道问答

## 请求约定

- 所有业务请求走 `/api/knowledge/**`，由 Vite 代理到 `http://127.0.0.1:8080`。
- Session 使用同源 Cookie；写请求带 `X-CSRF-Token`。
- 401 会触发 `senzhi:knowledge-expired`，页面回到登录状态。

`npm run build` 输出 `dist`；生产部署需要配置 `/api` 反向代理和 history 路由回退。
