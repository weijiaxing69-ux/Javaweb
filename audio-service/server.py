"""Local BirdNET adapter. Audio never leaves this machine. Run through the main guard."""
import csv
import io
import math
import os
from pathlib import Path
import tempfile
import threading

os.environ.setdefault("BIRDNET_APP_DATA", str(Path(__file__).resolve().parents[1] / "runtime" / "birdnet-models"))
import birdnet
import soundfile as sf
from flask import Flask, jsonify, request

app = Flask(__name__)
app.config['MAX_CONTENT_LENGTH'] = 12 * 1024 * 1024
model = None
lock = threading.Lock()
MIN_CONFIDENCE = float(os.environ.get('BIRDNET_MIN_CONFIDENCE', '0.80'))


@app.get('/health')
def health():
    return jsonify(ready=model is not None, provider='BIRDNET', model='2.4')


@app.post('/recognize')
def recognize():
    data = request.get_data(cache=False)
    try:
        info = sf.info(io.BytesIO(data))
    except Exception:
        return jsonify(message='无法解码音频，请上传 WAV、FLAC 或 MP3'), 400
    if info.format not in ('WAV', 'WAVEX', 'FLAC', 'MP3') or not 3 <= info.duration <= 60:
        return jsonify(message='请上传 3 至 60 秒的 WAV、FLAC 或 MP3 音频'), 400
    if model is None:
        return jsonify(message='BirdNET 模型尚未就绪'), 503
    with lock, tempfile.TemporaryDirectory(prefix='senzhi-audio-') as directory:
        audio_path = Path(directory) / 'input.wav'
        samples, rate = sf.read(io.BytesIO(data), dtype='float32')
        sf.write(audio_path, samples, rate)
        try:
            predictions = model.predict(str(audio_path))
            output = Path(directory) / 'predictions.csv'
            predictions.to_csv(str(output))
            best = {}
            with output.open(encoding='utf-8-sig', newline='') as stream:
                for row in csv.DictReader(stream):
                    name = row.get('species_name', '')
                    score = float(row.get('confidence', 0))
                    if name and math.isfinite(score) and score >= MIN_CONFIDENCE:
                        best[name] = max(best.get(name, 0), score)
            candidates = [dict(name=name, score=score) for name, score in
                          sorted(best.items(), key=lambda item: item[1], reverse=True)[:5]]
            return jsonify(provider='BIRDNET_2_4', result=candidates,
                           duration=info.duration,
                           threshold=MIN_CONFIDENCE,
                           message='' if candidates else f'未检出模型分数达到 {MIN_CONFIDENCE:.0%} 的鸟类候选')
        except Exception:
            app.logger.exception('BirdNET prediction failed')
            return jsonify(message='音频分析失败，请检查音频内容或服务日志'), 502


if __name__ == '__main__':
    # Windows prediction workers reimport this module; never load models at import time.
    print('Starting local BirdNET (first startup downloads the model).', flush=True)
    model = birdnet.load('acoustic', '2.4', 'tf', library='litert')
    app.run(host='127.0.0.1', port=8091, debug=False, use_reloader=False)
