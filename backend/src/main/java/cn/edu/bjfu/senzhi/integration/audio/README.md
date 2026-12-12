# BirdNET 本地音频适配

`BirdNetClient` 调用仅监听 `127.0.0.1:8091` 的 BirdNET 本地服务。前端上传先经过登录检查，再由 Java 写入现有 `file_record`、`identify_task`、`identify_result` 记录。支持 3–60 秒、10 MB 以内 WAV/FLAC/MP3。当前模型只识别鸟类声音，不应描述为所有动物声音分类。

模型环境和启动方式见工作区 `audio-service/README.md`。V3.0 模型及分数需按具体地区、录音质量和环境噪声验证；模型分数不是校准的概率保证。
