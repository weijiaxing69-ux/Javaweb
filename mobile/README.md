# 森知移动端（成员2知识模块）

本目录只保留知识模块移动页面：物种图鉴、科普文章、知道问答、收藏、登录，以及专家/管理员使用的维护入口。

## H5 调试

```powershell
npm ci
npm run dev:h5
```

电脑预览 http://127.0.0.1:5190 。H5 的 `/api` 默认代理到 `http://127.0.0.1:8080`，可用 `SENZHI_MOBILE_BACKEND` 修改。

手机连接同一局域网时，在知识页登录区的“服务连接”填写电脑局域网地址（如 `http://192.168.1.10:8080`）；手机上的 `127.0.0.1` 指手机自身。H5 可留空，由 Vite 代理。

## 编译和测试

```powershell
npm test
npm run build:h5
npm run build:app
npm run build:mp-weixin
```

输出在 `unpackage/dist/build/`。`build:app` 只生成 App 运行资源，不生成 APK；APK 需要在 HBuilderX 中配置 DCloud AppID 和 Android 签名后打包。

## 页面入口

`pages/modules/knowledge/index`，已注册在 `pages.json`。页面使用 `services/knowledge/index.js` 调用 `/api/knowledge/**`，Session 和 CSRF 由 `services/http.js` 维护。

专家或管理员在知识页点击“维护”进入 `pages/modules/knowledge/manage`，可处理物种审核、文章发布、关系审核、知识节点和专家问题；物种/文章的新建和编辑分别复用 `species-edit`、`article-edit` 页面，同样受服务端角色和 CSRF 校验。
