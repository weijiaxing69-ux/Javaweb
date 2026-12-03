# Vue 桌面端

在本目录执行 npm ci、npm run dev，访问 http://localhost:5173 。使用 npm（非 Maven）管理依赖。

Vite 开发代理将 /api 和 /teaching 转到 127.0.0.1:8080，可用 BACKEND_URL 环境变量修改。Session 请求统一用相对地址，不要有的请求使用 localhost、有的使用 127.0.0.1。

npm run build 输出 dist。生产部署要另外配置 API 反向代理和 history 路由回退，Vite 开发代理不会被打包进 dist。

当前只有模块导航和进程健康检查，没有业务 CRUD、登录、识别和地图。
