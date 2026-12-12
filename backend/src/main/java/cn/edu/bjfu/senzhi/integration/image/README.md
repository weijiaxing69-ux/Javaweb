# integration/image

# 图像识别服务适配

`BaiduImageRecognitionClient` 通过百度图像组合接口请求 `animal`、`plant` 或 `multi_object_detect` 场景（计数入口），密钥从 `BAIDU_IMAGE_API_KEY` 和 `BAIDU_IMAGE_SECRET_KEY` 环境变量读取，不写入源码或前端。

浏览器调用 `POST /api/recognition/image`（multipart 字段：`image`、`scene`），接口要求登录 Session。图片上限 4 MB，当前接受 JPEG、PNG、BMP。第一次请求会取得 access token，后续在过期前缓存。原文件保存在后端私有存储目录，任务与结果写入 `file_record`、`identify_task`、`identify_result`；用户可通过 `GET /api/recognition/tasks` 查询最近50条、通过 `GET /api/recognition/tasks/{taskId}` 查看单条记录。

目前支持动物、植物图片识别和多主体检测计数入口。动物个体身份比对、植物器官细分、动物声音识别仍需要专用模型或其他供应商接口。

可用 `scripts/test-baidu-image.ps1` 在本机交互式输入凭证并直接测试服务。凭证不会显示或落盘；不要把密钥发到聊天或提交到 Git。
