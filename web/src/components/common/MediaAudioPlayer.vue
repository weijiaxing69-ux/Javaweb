<script setup>
import { onMounted, ref } from 'vue'

defineProps({
  src: { type: String, required: true },
  label: { type: String, default: '现场音频' }
})

const player = ref(null)
const playing = ref(false)
const currentTime = ref(0)
const duration = ref(0)
const volume = ref(0.8)

onMounted(() => {
  if (player.value) player.value.volume = volume.value
})

function formatTime(value) {
  if (!Number.isFinite(value) || value < 0) return '0:00'
  const minutes = Math.floor(value / 60)
  const seconds = Math.floor(value % 60).toString().padStart(2, '0')
  return `${minutes}:${seconds}`
}

async function togglePlayback() {
  if (!player.value) return
  if (player.value.paused) {
    try {
      await player.value.play()
      playing.value = true
    } catch {
      playing.value = false
    }
  } else {
    player.value.pause()
    playing.value = false
  }
}

function updateTime() {
  if (!player.value) return
  currentTime.value = player.value.currentTime || 0
  duration.value = Number.isFinite(player.value.duration) ? player.value.duration : 0
}

function seek(event) {
  if (!player.value || !duration.value) return
  player.value.currentTime = Number(event.target.value)
  currentTime.value = player.value.currentTime
}

function setVolume(event) {
  volume.value = Number(event.target.value)
  if (player.value) {
    player.value.volume = volume.value
    player.value.muted = volume.value === 0
  }
}
</script>

<template>
  <div class="media-audio-player" :aria-label="label">
    <audio
      ref="player"
      class="media-audio-source"
      :src="src"
      preload="metadata"
      @loadedmetadata="updateTime"
      @timeupdate="updateTime"
      @play="playing = true"
      @pause="playing = false"
      @ended="playing = false"
    />
    <div class="audio-playback-row">
      <button type="button" class="audio-play-button" :aria-label="playing ? '暂停音频' : '播放音频'" @click="togglePlayback">
        {{ playing ? 'Ⅱ' : '▶' }}
      </button>
      <span class="audio-time">{{ formatTime(currentTime) }} / {{ formatTime(duration) }}</span>
      <input
        class="audio-range audio-seek"
        type="range"
        min="0"
        :max="Math.max(duration, 0.1)"
        :value="currentTime"
        :style="{ '--range-progress': `${duration ? currentTime / duration * 100 : 0}%` }"
        :disabled="!duration"
        aria-label="音频播放进度"
        @input="seek"
      />
    </div>
    <label class="audio-volume-row">
      <span>音量</span>
      <input
        class="audio-range"
        type="range"
        min="0"
        max="1"
        step="0.05"
        :value="volume"
        :style="{ '--range-progress': `${volume * 100}%` }"
        aria-label="音量"
        @input="setVolume"
      />
      <output>{{ Math.round(volume * 100) }}%</output>
    </label>
  </div>
</template>

<style scoped>
.media-audio-player{display:grid;gap:8px;min-width:0;padding:9px 10px;border:1px solid #e6ece6;border-radius:10px;background:#f5f8f5}
.media-audio-source{position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0,0,0,0);white-space:nowrap}
.audio-playback-row{display:grid;grid-template-columns:30px 65px minmax(35px,1fr);align-items:center;gap:8px;min-width:0}
.audio-play-button{display:grid;place-items:center;width:30px;height:30px;padding:0;border:0;border-radius:50%;background:#e2eee4;color:#246143;font-size:12px;cursor:pointer;transition:background .15s,transform .15s}
.audio-play-button:hover{transform:scale(1.05);background:#d4e7d8}
.audio-time{color:#63766a;font-size:9px;font-variant-numeric:tabular-nums;white-space:nowrap}
.audio-volume-row{display:grid;grid-template-columns:30px minmax(0,1fr) 32px;align-items:center;gap:8px;color:#78877d;font-size:9px}
.audio-volume-row output{text-align:right;color:#45644d;font-variant-numeric:tabular-nums}
.audio-range{width:100%;height:4px;margin:0;appearance:none;border:0;border-radius:99px;background:linear-gradient(to right,#43835a var(--range-progress),#d9e2da var(--range-progress));cursor:pointer}
.audio-range::-webkit-slider-thumb{width:12px;height:12px;appearance:none;border:2px solid #fff;border-radius:50%;background:#34754c;box-shadow:0 1px 4px #1d432d44}
.audio-range::-moz-range-thumb{width:9px;height:9px;border:2px solid #fff;border-radius:50%;background:#34754c;box-shadow:0 1px 4px #1d432d44}
.audio-range:disabled{opacity:.55;cursor:default}
</style>
