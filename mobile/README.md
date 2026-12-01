# uni-app 移动源码骨架

当前采用 Vue3 HBuilderX 项目格式。package.json 是项目说明，不含 CLI 构建配置，不能在本目录直接 npm run dev。当前没有安装/配置 HBuilderX 编译器、AppID 或构建 APK，也未实机验证。

1. 使用支持 uni-app Vue3 的 HBuilderX 导入 mobile。
2. 在 manifest.json 中申请填写对应 App/小程序 AppID；目前为空。
3. config/env.js 配置 Java 地址。真机 localhost 指手机，应改为电脑局域网地址。
4. 电脑后端按需要通过 SERVER_ADDRESS=0.0.0.0 在可信开发网络监听，按实际情况配置网络访问；H5 跨域需开发代理或明确允许来源，生产 HTTPS。
5. 在 Android App 基座验证，再配置地图、GPS、相机等权限与平台依赖；这些功能尚未实现。

Session 登录待实现：H5 用 Cookie；App/小程序必须验证各自会话凭证携带行为，必要时仅在请求层管理后端返回的凭证，退出清理。不能把本地 role/userId 当作权限。

六个模块的页面是待开发入口，不能代替任务书要求的全功能移动端、GPS 和两端数据一致性。
