# 成员6第一阶段：环境与接口准备

本项目按完成条件推进，日期排期仅作原计划参考。移动端采用微信小程序。

## 第一阶段交付

- 使用本机Java17、Maven3.9.9和Node24；工具路径保存在被忽略的runtime/dev-tools.local.json。
- 独立MySQL8.0.45开发实例，监听127.0.0.1:3307；业务库senzhi_member6。
- 原有MySQL5.1服务继续使用3306；本项目连接配置写入被忽略的application-local.yml。
- 基线按编号导入50张表、8个视图、6个角色；角色种子不创建用户或演示业务数据。
- 同步成员5/6代码分工说明；提交计划草稿DTO/VO、点位校验和接口合同。
- 构建、数据库只读校验及实际启动结果以本目录verification.json的实测记录为准。

工具来源：MySQL官方归档 https://cdn.mysql.com/archives/mysql-8.0/mysql-8.0.45-winx64.zip，
官方MD5 b9f487276578ab1d1675b30952a5220f；
Node官方 https://nodejs.org/dist/v24.23.0/ ，按官方SHASUMS256.txt校验。
MySQL程序及数据使用独立英文目录，避免Windows配置文件与中文路径的兼容问题。
本机工具不复制进组内源码。

## 本机运行

在Platform根目录执行：

~~~powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev/Start-Database.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev/Start-Backend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev/Start-Web.ps1
~~~

构建与验证：

~~~powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev/Build-Backend.ps1 -DatabaseChecks
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev/Start-Web.ps1 -Build
~~~

本机监听默认仅回环。小程序真机联调时后端增加-Lan，并在移动配置中填写电脑实际局域网地址；
微信开发者工具的本地调试设置与真机网络检查分别落实，生产环境按微信平台合法域名要求配置。

停止独立开发数据库使用scripts/dev/Stop-Database.ps1；该脚本核对3307进程与本实例配置后再停止。
普通单元测试不要求数据库；-DatabaseChecks显式启用数据库只读集成检查。

## 下一阶段前置条件

- 成员1与成员5确认接口合同中的身份、锁、状态服务和事务边界。
- 提供可用微信小程序AppID、安装微信开发者工具/HBuilderX，落实定位权限及隐私配置。
- 手机实际验证网络、会话、定位和上传后再登记“真机通过”；模拟器位置不作为GPS实测。
- 接入真实用户与授权任务，再实现计划草稿Mapper、Service、Controller和两端页面。

本阶段不对外暴露未经鉴权的业务写入API，不创建临时管理员或绕过任务归属。
