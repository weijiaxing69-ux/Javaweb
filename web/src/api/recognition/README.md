# 识别 API

`recognition.js` 统一封装图片与鸟声音频上传、本人最近识别任务查询和单条任务查询，复用 `api/http.js` 与 JSESSIONID Session。

- `POST /api/recognition/image`：百度动物、植物或多主体图像识别。
- `POST /api/recognition/audio`：本机 BirdNET 鸟声音频识别。
- `GET /api/recognition/tasks` 与 `GET /api/recognition/tasks/{id}`：查询本人识别历史。
