# 森知移动端（成员5）

成员5的单位、成员、项目、作业区、分区及任务管理页面共23个已接入Java后端。支持共享账号登录、后端权限校验、Session/CSRF、通知阅读、任务分派/取消/重开和计划草稿摘要。其他成员的模块仍是待开发入口，不代表整个系统已完成。

## 本机调试

在Platform目录执行（先保证MySQL的senzhi库正常运行）：

```powershell
powershell -ExecutionPolicy Bypass -File tools/start-mobile-backend.ps1
cd mobile
npm ci
npm run dev:h5
```

电脑预览 http://127.0.0.1:5190 。手机连接同一局域网，在浏览器打开启动日志显示的电脑局域网地址及5190端口。H5的“我的→服务连接”保持空地址，使用同站点代理；后端默认为18080，可通过启动前的SENZHI_MOBILE_BACKEND环境变量修改代理目标。手机无法连接时，检查实际网卡IP和Windows专用网络防火墙设置。

App/小程序的“我的→服务连接”填写 `http://电脑局域网IP:18080`，保存后检查连接并登录。手机上的127.0.0.1指手机自身。测试账号fw_manager_a、fw_worker_a、fw_admin，密码均为123456；角色和单位范围由后端决定。

移动调试后端独立监听18080，Windows桌面程序使用自己的18680服务；两者读写同一MySQL数据库。启动脚本使用已打包的desktop/resources/backend/backend.war和内置JRE；后端源码变化时先在desktop执行npm run prepare:resources。可用DB_URL、DB_USERNAME、DB_PASSWORD环境变量覆盖数据库连接。日志在runtime/mobile-backend。停止时在Platform目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File tools/stop-mobile-backend.ps1
```

## 编译和测试

在mobile目录执行：

```powershell
npm test
npm run build:h5
npm run build:app
npm run build:mp-weixin
```

输出分别为unpackage/dist/build/h5、app、mp-weixin。build:app生成App运行资源，**不生成APK**。使用HBuilderX导入mobile源码，在manifest.json申请并填写自己的DCloud AppID，配置Android签名后打包；微信小程序需填写自己的微信AppID、合法HTTPS请求域名和定位权限，开发工具的局域网HTTP仅供调试。

不要把H5输出直接使用file://打开。H5部署需要静态服务器及/api同站点反向代理；生产环境使用HTTPS。

Platform/tools/fieldwork_mobile_ui.cjs是实际uni-app H5的390像素触屏回归检查，测试截图和结果在runtime/mobile-ui；需先启动上述后端及H5开发服务，并提供Playwright运行环境。tools/fieldwork_mobile_check.cjs另检查全部Vue文件语法、页面注册及相对导入。

## 区域编辑和实机边界

区域编辑使用WGS84坐标网格，提供多边形、矩形、圆形、顶点拖动、手工GeoJSON及所属作业区轮廓，保存时由后端检查空间边界和版本冲突。该网格是坐标示意图，没有道路、卫星图或第三方地图底图。

“获取当前位置”调用系统WGS84定位，仅用于填写区域中心，不充当现场任务到达证据。manifest已配置系统定位模块及Android定位权限；实际GPS精度、授权拒绝、不同手机的触摸行为及原生Cookie仍需真机验证。手机浏览器定位一般需要HTTPS；App网络行为也需在所用Android打包环境中验证。

当前已通过H5、App资源、微信小程序三种编译；AppID和签名尚未提供，没有生成或验证APK。Windows桌面应用继续使用原来的安装入口。
