# 成员6微信小程序

本阶段页面覆盖任务计划、计划地图示意图、GPS到点核验、例外申请/处理和无人机架次记录；提交、验收与统计尚未实现。

计划草稿页源码为 `pages/modules/execution/tasks/plan.vue`，现场执行页为 `tasks/field.vue`，架次记录页为 `tasks/flights.vue`，均已登记到 `pages.json`。入口位于execution模块首页。
计划页支持绘制样点、样线、无人机巡查区和起降点；该页面按WGS84任务边界绘制本地示意图，不加载在线地图底图。现场页调用微信定位，提交定位证据后由服务端核验范围、距离和精度，并提供例外申请/处理。
组内真实登录、CSRF与任务分派适配器由组长接入。汇报演示使用单独的 `local,member6-demo` profile 和演示数据，步骤见 `docs/execution/member6-demo.md`。

需使用实际小程序AppID，并按微信公众平台要求完成定位隐私声明配置。
真机API地址使用电脑可达的局域网地址；Session Cookie/CSRF由公共请求层统一携带。
不以模拟器坐标、前端role/userId或本地保存的“已到达”作为服务端核验依据。
