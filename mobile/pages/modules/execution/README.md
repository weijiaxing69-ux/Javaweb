# 成员6微信小程序

业务范围：任务计划、点位、执行、GPS、到达核验、例外、提交、验收、无人机架次与统计。

计划草稿页源码为pages/modules/execution/tasks/plan.vue，已登记到pages.json；任务编号入口位于execution模块首页。
页面支持计划点/样线、无人机巡查区与起降点GeoJSON、影像要求JSON及快照编辑，并调用共同的Java草稿接口。无人机requirements结构待组内确认；当前登录会话/CSRF适配器尚未接入，因此接口默认失败关闭；地图绘制未实现。
使用HBuilderX或相应uni-app编译流程生成微信小程序后，在微信开发者工具运行；当前未进行编译或运行验证。

需使用实际小程序AppID，补充平台要求的定位用途、权限和隐私配置。
真机API地址使用电脑可达的局域网地址；Session Cookie/CSRF由公共请求层统一携带。
不以模拟器坐标、前端role/userId或本地保存的“已到达”作为服务端核验依据。
