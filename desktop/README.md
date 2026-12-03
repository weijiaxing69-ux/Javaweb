# 森知平台 Windows 桌面版

Windows x64 应用使用独立窗口，安装后从桌面或开始菜单打开，不需要启动浏览器、Node、Maven、Vite或手工启动Java。安装包包含已构建Vue界面、Java后端和精简Java运行环境。数据库继续使用本机MySQL，不自动删除、重建或覆盖数据。

## 使用

- release/Senzhi-1.1.0-x64-Setup.exe：安装向导，可选择目录，并建立桌面及开始菜单快捷方式。
- release/Senzhi-1.1.0-x64-Portable.exe：免安装单文件，首次运行需要解压运行环境，可能稍慢。
- release/win-unpacked/森知平台.exe：解压目录版；必须保留同目录所有文件。
- 当前完成的业务是成员5的单位、项目、区域和任务基础管理；桌面封装不代表其他业务模块已实现。

本机MySQL服务需要运行，库senzhi应已导入database/schema的三个脚本；本机此前已完成导入及演示数据初始化。单位管理者fw_manager_a、管理员fw_admin，演示密码均为123456。

首次运行默认读取本机senzhi库，账号senzhi_app。配置保存在 `%APPDATA%/SenzhiDesktop/desktop-settings.json`。可从“帮助→数据库配置”打开，修改后重启应用；启动失败页也可打开配置并重试。日志在同目录logs/。口令只用于本机课设演示；配置文件不提交仓库。

应用内部默认业务端口18680，界面端口自动分配，均只监听127.0.0.1；用户无需记忆或打开网址。应用关闭时只停止它自己启动的Java进程，复用的已有服务不主动结束。

换电脑时仍需安装MySQL并导入随应用resources/database附带的SQL和演示数据，配置对应数据库账号。Java运行环境已内置。

## 构建与验证

需要Node 22.12+、Maven、含jlink的JDK17+：

```powershell
cd desktop
npm ci
node node_modules/electron/install.js
npm run dist
```

如果Maven不在PATH，设置SENZHI_MAVEN为mvn.cmd完整路径；SENZHI_JAVA_HOME可指定JDK目录。构建脚本先构建Java和Vue，再复制业务文件并生成Java运行环境。准备阶段应先关闭正在运行该WAR的开发服务，避免Windows文件锁导致重打包失败。resources与release均不提交Git。

`node --test scripts/server.test.cjs` 检查生产路由、同源API转发和Host限制。`node scripts/check.cjs release/win-unpacked/森知平台.exe` 使用Playwright Electron检查启动错误、配置重试、真实登录、任务列表、渲染隔离和关闭时服务退出；运行此检查需要可解析playwright依赖。

应用没有配置代码签名证书，因此Windows可能显示未知发布者；构建产物可本机运行。发布给其他用户时可由项目负责人配置正式签名证书。
