<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { getRecentRecognitionTasks, getRecognitionTask, recognizeAudio, recognizeImage } from '../../api/recognition/recognition.js'
import { authState, clearCurrentUser } from '../../state/auth.js'
import { useRoute, useRouter } from 'vue-router'

const router = useRouter()
const route = useRoute()

const fileInput = ref(null)
// 知图与知音共用本页，入口通过路由 meta 决定默认模式。
const mediaMode = ref(route.meta.mode === 'audio' ? 'audio' : 'image')
watch(() => route.meta.mode, mode => {
  if (mode === 'image' || mode === 'audio') switchMode(mode)
})
const selectedFile = ref(null)
const previewUrl = ref('')
const scene = ref('animal')
const loading = ref(false)
const errorMessage = ref('')
const recognition = ref(null)
const history = ref([])

const resultText = computed(() => recognition.value
  ? JSON.stringify(recognition.value.result, null, 2)
  : '')

const isGuest = computed(() => !authState.user)
const modeTitle = computed(() => (mediaMode.value === 'audio' ? '知音' : '知图'))
const loginPath = computed(() => ({ path: '/login', query: { redirect: mediaMode.value === 'audio' ? '/zhiyin' : '/zhitu' } }))

function clearPreview() {
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
}

function selectFile(file) {
  errorMessage.value = ''
  recognition.value = null
  clearPreview()
  if (!file) {
    selectedFile.value = null
    return
  }
  const extension = file.name.split('.').pop()?.toLowerCase()
  const validImage = mediaMode.value === 'image'
    && (file.type.startsWith('image/') || ['jpg', 'jpeg', 'png', 'bmp'].includes(extension))
  const validAudio = mediaMode.value === 'audio'
    && (file.type.startsWith('audio/') || ['wav', 'flac', 'mp3'].includes(extension))
  if (!validImage && !validAudio) {
    selectedFile.value = null
    errorMessage.value = mediaMode.value === 'image'
      ? '请选择 JPEG、PNG 或 BMP 图片'
      : '请选择 WAV、FLAC 或 MP3 鸟声音频'
    return
  }
  const maxSize = mediaMode.value === 'image' ? 4 * 1024 * 1024 : 10 * 1024 * 1024
  if (file.size > maxSize) {
    selectedFile.value = null
    errorMessage.value = mediaMode.value === 'image' ? '图片不能超过 4 MB' : '音频不能超过 10 MB'
    return
  }
  selectedFile.value = file
  previewUrl.value = URL.createObjectURL(file)
}

function switchMode(mode) {
  mediaMode.value = mode
  selectedFile.value = null
  recognition.value = null
  errorMessage.value = ''
  clearPreview()
  if (fileInput.value) fileInput.value.value = ''
}

/** 顶部页签切换时同步地址，便于直接分享“知图/知音”入口。 */
function navigateMode(mode) {
  if (mediaMode.value === mode) return
  router.push(mode === 'audio' ? '/zhiyin' : '/zhitu')
}

function onFileChange(event) {
  selectFile(event.target.files?.[0])
}

async function submitRecognition() {
  if (!selectedFile.value || loading.value) return
  loading.value = true
  errorMessage.value = ''
  recognition.value = null
  try {
    recognition.value = mediaMode.value === 'audio'
      ? await recognizeAudio(selectedFile.value)
      : await recognizeImage(selectedFile.value, scene.value)
    await loadHistory()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function loadHistory() {
  // 游客没有个人识别历史，直接跳过请求，避免把 401 当成错误弹出来。
  if (isGuest.value) {
    history.value = []
    return
  }
  try {
    history.value = await getRecentRecognitionTasks()
  } catch (error) {
    if (error.status === 401) {
      clearCurrentUser()
      await router.replace('/login')
    } else {
      errorMessage.value = error.message
    }
  }
}

async function openHistory(taskId) {
  errorMessage.value = ''
  try {
    recognition.value = await getRecognitionTask(taskId)
  } catch (error) {
    errorMessage.value = error.message
  }
}

onBeforeUnmount(clearPreview)
onMounted(loadHistory)
</script>

<template>
  <main class="recognition-page">
    <header class="page-heading">
      <p class="eyebrow">SPECIES RECOGNITION</p>
      <h1>{{ modeTitle }}</h1>
      <nav v-if="!isGuest" class="recog-entries" aria-label="样本与观察">
        <RouterLink to="/recognition/samples">样本管理<span>上传、查看和删除图片/音频素材</span></RouterLink>
        <RouterLink to="/recognition/observations">观察记录<span>登记物种、时间、生境和位置</span></RouterLink>
      </nav>
      <p>{{ mediaMode === 'audio' ? '鸟声音频由本机 BirdNET 模型分析，结果标注来源与置信度。' : '图片通过百度图像识别，返回可关联图鉴的候选物种。' }}</p>
    </header>

    <section class="recognition-card">
      <div class="mode-switch" role="tablist" aria-label="选择识别方式">
        <button type="button" role="tab" :aria-selected="mediaMode === 'image'" :class="{ active: mediaMode === 'image' }" :disabled="loading" @click="navigateMode('image')">知图 · 图片识别</button>
        <button type="button" role="tab" :aria-selected="mediaMode === 'audio'" :class="{ active: mediaMode === 'audio' }" :disabled="loading" @click="navigateMode('audio')">知音 · 鸟声识别</button>
      </div>

      <div v-if="isGuest" class="guest-lock">
        <p>游客可以浏览图鉴与科普内容，上传识别需要先登录。</p>
        <RouterLink class="home-btn primary" :to="loginPath">登录后使用{{ modeTitle }}</RouterLink>
      </div>

      <div v-if="mediaMode === 'image'" class="form-row">
        <label for="recognition-scene">识别类型</label>
        <select id="recognition-scene" v-model="scene" :disabled="loading">
          <option value="animal">动物识别</option>
          <option value="plant">植物识别</option>
          <option value="individual">个体比对（模拟个体库）</option>
          <option value="count">多主体检测与计数</option>
        </select>
      </div>

      <button v-if="!selectedFile" class="upload-zone" type="button" :disabled="loading || isGuest" @click="fileInput?.click()">
        <span class="upload-icon" aria-hidden="true">＋</span>
        <strong>{{ mediaMode === 'image' ? '选择图片' : '选择鸟声音频' }}</strong>
        <span>{{ mediaMode === 'image' ? '支持 JPEG、PNG、BMP，最大 4 MB' : '支持 WAV、FLAC、MP3，3–60 秒，最大 10 MB' }}</span>
      </button>

      <div v-else class="preview-panel">
        <img v-if="mediaMode === 'image'" :src="previewUrl" alt="待识别图片预览" />
        <audio v-else class="audio-preview" :src="previewUrl" controls preload="metadata">浏览器不支持音频预览。</audio>
        <div class="file-details">
          <strong>{{ selectedFile?.name }}</strong>
          <span>{{ (selectedFile.size / 1024).toFixed(1) }} KB</span>
        </div>
        <button class="text-button" type="button" :disabled="loading" @click="fileInput?.click()">更换图片</button>
      </div>

      <input ref="fileInput" class="visually-hidden" type="file" :accept="mediaMode === 'image' ? 'image/jpeg,image/png,image/bmp' : 'audio/wav,audio/flac,audio/mpeg,.wav,.flac,.mp3'" @change="onFileChange" />
      <p v-if="errorMessage" class="notice error" role="alert">{{ errorMessage }}</p>
      <button class="submit-button" type="button" :disabled="isGuest || !selectedFile || loading" @click="submitRecognition">
        {{ loading ? '正在识别…' : mediaMode === 'image' ? '开始图片识别' : '开始声音识别' }}
      </button>
      <p class="privacy-note">{{ mediaMode === 'image' ? '图片会发送到百度图像识别服务处理。' : '声音在本机 BirdNET 模型分析，不会发送到百度。当前识别范围是鸟类，不代表支持所有动物声音。' }}</p>
    </section>

    <section v-if="!isGuest" class="history-card">
      <div class="result-heading"><div><p class="eyebrow">RECENT TASKS</p><h2>最近识别</h2></div></div>
      <p v-if="history.length === 0" class="result-footnote">还没有识别记录。</p>
      <ul v-else class="history-list">
        <li v-for="task in history" :key="task.taskId">
          <button class="history-item" type="button" @click="openHistory(task.taskId)">
            <span class="history-copy">
              <strong>{{ task.fileName || `图片 #${task.fileId}` }}</strong>
              <small>任务 #{{ task.taskId }} · {{ task.taskType === 'ANIMAL' ? '动物图片' : task.taskType === 'PLANT' ? '植物图片' : task.taskType === 'AUDIO' ? '鸟声音频' : task.taskType === 'INDIVIDUAL' ? '个体比对' : '主体计数' }} · {{ task.createdAt || '刚刚' }}</small>
            </span>
            <span class="status" :class="task.status.toLowerCase()">{{ task.status }}</span>
          </button>
        </li>
      </ul>
    </section>

    <section v-if="recognition" class="result-card" aria-live="polite">
      <div class="result-heading">
        <div><p class="eyebrow">RESPONSE</p><h2>识别服务响应</h2></div>
        <span class="provider-badge">{{ recognition.provider }}</span>
      </div>
      <p class="result-meta">任务 #{{ recognition.taskId }} · 类型：{{ recognition.taskType === 'ANIMAL' ? '动物图片识别' : recognition.taskType === 'PLANT' ? '植物图片识别' : recognition.taskType === 'AUDIO' ? '鸟声音频识别' : recognition.taskType === 'INDIVIDUAL' ? '个体比对（模拟）' : '多主体检测与计数' }}</p>
      <p v-if="recognition.taskType === 'INDIVIDUAL'" class="notice audio-result-note">
        个体编号由图片摘要生成，属于可重复验证的模拟个体库匹配，不代表真实个体档案。
      </p>
      <p v-if="recognition.failureReason" class="notice error" role="alert">{{ recognition.failureReason }}</p>
      <p v-if="recognition.taskType === 'AUDIO' && recognition.result?.message" class="notice audio-result-note">{{ recognition.result.message }}</p>
      <ul v-if="recognition.results?.some(item => item.candidateName)" class="candidate-list">
        <li v-for="item in recognition.results" :key="item.rankNo">
          <span class="candidate-rank">{{ item.rankNo }}</span>
          <strong>{{ item.candidateName || '未命名候选' }}</strong>
          <span v-if="item.score !== null && item.score !== undefined" class="candidate-score">
            {{ (Number(item.score) * 100).toFixed(1) }}%
          </span>
          <span v-if="item.targetCount !== null && item.targetCount !== undefined" class="candidate-score">
            数量 {{ item.targetCount }}
          </span>
          <span v-if="item.individualCode" class="candidate-score">个体编号 {{ item.individualCode }}</span>
        </li>
      </ul>
      <details class="raw-result">
        <summary>查看服务商原始响应</summary>
        <pre>{{ resultText }}</pre>
      </details>
      <p class="result-footnote">任务状态和识别结果已保存，可在“最近识别”中再次查看。</p>
    </section>
  </main>
</template>

<style scoped>
.recognition-page { max-width: 900px; margin: 0 auto; color: #233d32; }
.page-heading { padding: 8px 0 25px; }
.eyebrow { margin: 0 0 8px; color: #638271; font-size: 11px; font-weight: 800; letter-spacing: .17em; }
.page-heading h1 { margin: 0; font-size: clamp(28px, 4vw, 38px); letter-spacing: -.035em; }
.page-heading > p:last-child { margin: 10px 0 0; color: #6c7d73; line-height: 1.7; }
.recog-entries { display: flex; flex-wrap: wrap; gap: 10px; margin: 14px 0 4px; }
.recog-entries a { display: grid; gap: 2px; padding: 10px 14px; color: #286348; background: #fff; border: 1px solid #d7e5db; border-radius: 11px; font-size: 13.5px; font-weight: 700; text-decoration: none; }
.recog-entries a span { color: #7a8e82; font-size: 11.5px; font-weight: 500; }
.recog-entries a:hover { border-color: #9dbca5; background: #f6fbf7; }
.recognition-card, .result-card { padding: clamp(18px, 4vw, 30px); background: #fff; border: 1px solid #dce7df; border-radius: 18px; box-shadow: 0 8px 26px rgba(29, 74, 51, .05); }
.mode-switch { display: flex; gap: 8px; margin-bottom: 20px; padding: 5px; background: #f1f6f2; border-radius: 12px; }
.mode-switch button { flex: 1; padding: 10px 12px; color: #63766b; background: transparent; border: 0; border-radius: 9px; font-weight: 700; cursor: pointer; }
.mode-switch button.active { color: #286348; background: #fff; box-shadow: 0 2px 8px rgba(29, 74, 51, .08); }
.mode-switch button:disabled { cursor: wait; }
.history-card { margin-top: 18px; padding: clamp(18px, 4vw, 26px); background: #fff; border: 1px solid #dce7df; border-radius: 18px; }
.form-row { display: grid; grid-template-columns: 90px minmax(0, 1fr); align-items: center; gap: 14px; margin-bottom: 18px; }
.form-row label { font-size: 14px; font-weight: 700; }
.form-row select { width: 100%; max-width: 270px; padding: 11px 13px; color: #284638; background: #fff; border: 1px solid #d4e0d7; border-radius: 10px; }
.upload-zone { display: grid; width: 100%; min-height: 205px; place-content: center; gap: 9px; color: #527361; background: #f8fbf8; border: 1.5px dashed #b8cdbd; border-radius: 15px; cursor: pointer; }
.upload-zone:hover { background: #f1f8f2; border-color: #7eaa8d; }
.upload-icon { font-size: 30px; line-height: 1; }
.upload-zone strong { color: #284d39; font-size: 16px; }
.upload-zone span:last-child, .file-details span { color: #829087; font-size: 12px; }
.preview-panel { display: flex; min-height: 180px; align-items: center; gap: 17px; padding: 15px; background: #f8fbf8; border: 1px solid #e3ebe4; border-radius: 14px; }
.preview-panel img { width: 150px; height: 150px; flex: 0 0 auto; object-fit: cover; background: #edf3ee; border-radius: 10px; }
.audio-preview { width: min(100%, 360px); }
.file-details { display: grid; min-width: 0; gap: 7px; }
.file-details strong { overflow-wrap: anywhere; }
.text-button { margin-left: auto; padding: 8px 12px; color: #376e50; background: transparent; border: 0; cursor: pointer; }
.submit-button { width: 100%; margin-top: 18px; padding: 13px 18px; color: white; background: #286348; border: 0; border-radius: 11px; font-weight: 750; cursor: pointer; }
.submit-button:hover:not(:disabled) { background: #1f5138; }
.submit-button:disabled { background: #a6b9ad; cursor: not-allowed; }
.privacy-note, .result-footnote { margin: 13px 0 0; color: #829087; font-size: 12px; line-height: 1.6; }
.notice { margin: 14px 0 0; padding: 11px 13px; border-radius: 10px; font-size: 13px; }
.error { color: #9d3f3a; background: #fff1ef; }
.audio-result-note { color: #6b684a; background: #faf6e7; }
.result-card { margin-top: 18px; }
.history-list { display: grid; gap: 8px; margin: 14px 0 0; padding: 0; list-style: none; }
.history-item { display: flex; width: 100%; align-items: center; justify-content: space-between; gap: 14px; padding: 12px 13px; color: #284638; text-align: left; background: #f8fbf8; border: 1px solid #e3ebe4; border-radius: 11px; cursor: pointer; }
.history-item:hover { border-color: #9dbca5; background: #f1f8f2; }
.history-copy { display: grid; min-width: 0; gap: 5px; }
.history-copy strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.history-copy small { color: #829087; font-size: 11px; }
.status { padding: 5px 8px; border-radius: 999px; font-size: 10px; font-weight: 800; }
.status.succeeded { color: #286348; background: #e6f4e9; }
.status.failed { color: #9d3f3a; background: #fff1ef; }
.status.processing, .status.pending { color: #886814; background: #fff7dd; }
.result-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.result-heading h2 { margin: 0; font-size: 20px; }
.provider-badge { padding: 6px 10px; color: #386d50; background: #edf6ef; border: 1px solid #d7e9da; border-radius: 999px; font-size: 11px; font-weight: 700; }
.result-meta { color: #687c70; font-size: 13px; }
.candidate-list { display: grid; gap: 8px; margin: 14px 0; padding: 0; list-style: none; }
.candidate-list li { display: flex; align-items: center; gap: 11px; padding: 11px 12px; background: #f8fbf8; border: 1px solid #e3ebe4; border-radius: 10px; }
.candidate-rank { display: grid; width: 25px; height: 25px; flex: 0 0 auto; place-items: center; color: #386d50; background: #e8f3e9; border-radius: 50%; font-size: 11px; font-weight: 800; }
.candidate-score { margin-left: auto; color: #638271; font-size: 12px; }
.raw-result { margin-top: 15px; }
.raw-result summary { color: #527361; font-size: 13px; cursor: pointer; }
.result-card pre { overflow: auto; max-height: 480px; margin: 12px 0; padding: 16px; color: #e4f0e7; background: #20392f; border-radius: 12px; font-size: 12px; line-height: 1.6; white-space: pre-wrap; overflow-wrap: anywhere; }
.visually-hidden { position: absolute; width: 1px; height: 1px; padding: 0; margin: -1px; overflow: hidden; clip: rect(0, 0, 0, 0); white-space: nowrap; border: 0; }
@media (max-width: 600px) { .form-row { grid-template-columns: 1fr; gap: 8px; } .preview-panel { align-items: flex-start; flex-wrap: wrap; } .preview-panel img { width: 110px; height: 110px; } .text-button { margin-left: 0; } }
</style>
