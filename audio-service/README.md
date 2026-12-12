# 本机 BirdNET 鸟声音频识别

项目图片识别调用百度图像服务；声音识别使用 BirdNET 2.4 本地模型，不要求额外云 API Key。音频仅在本机后端保存和分析。

## 启动

首次启动时，在工作区执行 VS Code 任务“声音识别：启动本地 BirdNET”。它会把约 77 MB 的模型下载到 `runtime/birdnet-models`，并监听仅本机地址 `127.0.0.1:8091`。以后可在“开发：启动前后端”任务中与其他服务一起启动。

独立启动命令：

```powershell
runtime/audio-venv/Scripts/python.exe audio-service/server.py
```

## 上传限制与能力

- 登录后调用 `POST /api/recognition/audio`，multipart 字段名为 `audio`。
- 接受 WAV、FLAC、MP3；音频长度为 3–60 秒，文件最大 10 MB。
- BirdNET 2.4 用于鸟类声音分类，不是所有动物声音通用分类器。
- 输出的置信度是每 3 秒分段的分数；接口把同一鸟种合并，按最高置信度返回前五项。
- 默认低于 80% 的候选不返回（可用 `BIRDNET_MIN_CONFIDENCE` 调整）；无候选时任务仍会成功完成，并显示“未检出”消息。该分数是模型输出，不保证等同于真实准确率。

BirdNET 模型使用非商业许可。课设/教学用途可用；分发或商用前请阅读[模型许可与可接受使用政策](https://github.com/birdnet-team/model-converter/blob/main/MODEL_LICENSE.md)。官方接口和模型说明见[BirdNET Python API](https://birdnet-team.github.io/BirdNET-Analyzer/)。
