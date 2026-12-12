<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { setActiveTaskId } from '../../auth/activeTask.js'
import { getPlanContext } from '../../api/execution/plan.js'
import { applyFieldException, getExecutionProgress, getFieldExceptions, getTaskMedia, recordPosition, startExecution, uploadSiteMedia } from '../../api/execution/flights.js'
import { parseGeometry, validWgs84 } from '../../utils/coordinates.js'
import CoordinateMapPicker from './CoordinateMapPicker.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const context = ref(null)
const progress = ref(null)
const exceptions = ref([])
const loading = ref(false)
const starting = ref(false)
const locating = ref(false)
const recording = ref(false)
const submittingException = ref(false)
const uploadingMedia = ref(false)
const message = ref('')
const messageKind = ref('info')
const lastCheck = ref(null)
const gps = reactive({ longitude: '', latitude: '', accuracyM: '', measuredAt: '', source: 'MANUAL', ready: false,
  rawLongitude: '', rawLatitude: '', hasGps: false, corrected: false, correctionReason: '', sourceReason: '' })
const exceptionForm = reactive({ exceptionType: 'ARRIVAL_BLOCKED', reason: '', waiveArrival: true, waiveMaterial: false })
const observation = reactive({ observedAt: '', habitat: '', quantity: '', behavior: '', speciesName: '待鉴定' })
const observationDrafts = ref([])
const photoFiles = ref([])
const audioFiles = ref([])
const taskMedia = ref([])
const mediaBySite = reactive({})
const selectedSiteId = ref('')
const pointSites = computed(() => (progress.value?.sites ?? []).filter(site => site.siteType === 'POINT'))
const mustVisitSites = computed(() => pointSites.value.filter(site => site.mustVisit))
const isDroneTask = computed(() => context.value?.executionMethod === 'DRONE')
const isRunning = computed(() => progress.value?.taskStatus === 'RUNNING')
const canRecord = computed(() => ['RUNNING', 'NEEDS_CORRECTION'].includes(progress.value?.taskStatus))
const canSubmit = computed(() => ['RUNNING', 'NEEDS_CORRECTION'].includes(progress.value?.taskStatus))
const canUseFieldTools = computed(() => Boolean(progress.value?.planId) && ['PENDING_START', 'RUNNING', 'NEEDS_CORRECTION'].includes(progress.value?.taskStatus))
const selectedSite = computed(() => pointSites.value.find(site => String(site.siteId) === String(selectedSiteId.value)) || null)
const selectedObservationDraft = computed(() => observationDrafts.value.find(item => String(item.siteId) === String(selectedSiteId.value)) || null)
const selectedSiteMedia = computed(() => taskMedia.value.filter(item => item.targetType === 'FIELD_EXECUTION_SITE' && String(item.targetId) === String(selectedSiteId.value)))
const selectedSitePhotos = computed(() => selectedSiteMedia.value.filter(item => item.mediaType === 'IMAGE'))
const selectedSiteAudio = computed(() => selectedSiteMedia.value.filter(item => item.mediaType === 'AUDIO'))
const selectedSitePoint = computed(() => {
  const geometry = parseGeometry(selectedSite.value?.geometry)
  const point = geometry?.type === 'Point' ? geometry.coordinates?.map(Number) : null
  return point?.length === 2 && validWgs84(point[0], point[1]) ? point : null
})
const completion = computed(() => progress.value?.requiredSiteCount ? Math.round(progress.value.passedSiteCount * 100 / progress.value.requiredSiteCount) : 0)

function tell(text, kind = 'info') { message.value = text; messageKind.value = kind }
function statusLabel(status) { return ({ DRAFT: '待发布计划', PENDING_ACCEPT: '等待人员接收', PENDING_START: '等待开始', RUNNING: '执行中', PENDING_REVIEW: '等待验收', NEEDS_CORRECTION: '退回补正中', COMPLETED: '已完成', PENDING: '待处理', APPROVED: '已批准', REJECTED: '未批准' })[status] || status || '—' }
function resultLabel(result) { return ({ PASSED: '已通过', FAILED: '未通过', NOT_CHECKED: '未核验' })[result] || '未核验' }
function formatDate(value) { return value ? new Intl.DateTimeFormat('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }).format(new Date(value)) : '—' }
function exceptionLabel(type) { return ({ ARRIVAL_BLOCKED: '无法按计划到达', SITE_UNREACHABLE: '样点无法进入', WEATHER: '天气影响', MATERIAL_SHORTAGE: '材料不足', OTHER: '其他情况' })[type] || type }
function localDate() { const now = new Date(); return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}` }
function observationStorageKey() { return `senzhi-field-observations:${taskId.value}` }
function readObservationDrafts() {
  try { return JSON.parse(localStorage.getItem(observationStorageKey()) || '[]') } catch { return [] }
}
function loadObservationDraft() {
  observationDrafts.value = readObservationDrafts()
  const saved = observationDrafts.value.find(item => String(item.siteId) === String(selectedSiteId.value))
  Object.assign(observation, saved ? {
    observedAt: saved.observedAt || localDate(), habitat: saved.habitat || '', quantity: saved.quantity ?? '',
    behavior: saved.behavior || '', speciesName: saved.speciesName || '待鉴定'
  } : { observedAt: localDate(), habitat: '', quantity: '', behavior: '', speciesName: '待鉴定' })
  const media = mediaBySite[String(selectedSiteId.value)] || { photos: [], audio: [] }
  photoFiles.value = media.photos
  audioFiles.value = media.audio
}
function reset() {
  context.value = null; progress.value = null; exceptions.value = []; lastCheck.value = null
  Object.assign(gps, { longitude: '', latitude: '', accuracyM: '', measuredAt: '', source: 'MANUAL', ready: false, rawLongitude: '', rawLatitude: '', hasGps: false, corrected: false, correctionReason: '', sourceReason: '' })
  Object.assign(observation, { observedAt: localDate(), habitat: '', quantity: '', behavior: '', speciesName: '待鉴定' })
  observationDrafts.value = []; photoFiles.value = []; audioFiles.value = []; taskMedia.value = []; selectedSiteId.value = ''
  Object.keys(mediaBySite).forEach(key => delete mediaBySite[key])
}

async function load() {
  if (!taskId.value) return tell('缺少任务编号。', 'error')
  const requestedTaskId = taskId.value
  loading.value = true
  try {
    const [nextContext, nextProgress, nextExceptions, nextMedia] = await Promise.all([getPlanContext(requestedTaskId), getExecutionProgress(requestedTaskId), getFieldExceptions(requestedTaskId), getTaskMedia(requestedTaskId)])
    if (requestedTaskId !== taskId.value) return
    context.value = nextContext
    setActiveTaskId(nextContext.taskId, nextContext.executionMethod)
    progress.value = nextProgress
    exceptions.value = nextExceptions
    taskMedia.value = nextMedia
    if (!selectedSiteId.value || !pointSites.value.some(site => String(site.siteId) === String(selectedSiteId.value))) {
      selectedSiteId.value = mustVisitSites.value[0]?.siteId || pointSites.value[0]?.siteId || ''
    }
  } catch (error) { if (requestedTaskId === taskId.value) tell(error.message || '读取现场任务失败。', 'error') }
  finally { if (requestedTaskId === taskId.value) loading.value = false }
}

watch(taskId, () => { reset(); load() }, { immediate: true })

async function startTask() {
  if (starting.value) return
  starting.value = true
  try { await startExecution(taskId.value); tell('任务已开始，可以记录现场定位。', 'success'); await load() }
  catch (error) { tell(error.message || '开始任务失败。', 'error') }
  finally { starting.value = false }
}

function captureLocation() {
  if (!navigator.geolocation) return tell('当前浏览器不支持定位，请使用支持定位的设备。', 'error')
  if (!canUseFieldTools.value) return tell('请等待负责人发布有效计划后再获取定位。', 'error')
  locating.value = true
  tell('正在获取设备位置…')
  navigator.geolocation.getCurrentPosition(position => {
    gps.longitude = String(position.coords.longitude)
    gps.latitude = String(position.coords.latitude)
    gps.rawLongitude = gps.longitude
    gps.rawLatitude = gps.latitude
    gps.accuracyM = String(position.coords.accuracy)
    gps.measuredAt = new Date(position.timestamp).toISOString()
    gps.source = 'GPS'
    gps.ready = true
    gps.hasGps = true
    gps.corrected = false
    gps.correctionReason = ''
    gps.sourceReason = ''
    locating.value = false
    tell(`设备定位已获取，当前精度约 ${Math.round(position.coords.accuracy)} 米。`, 'success')
  }, error => {
    locating.value = false
    const reason = error.code === 1 ? '浏览器未授予位置权限，请在地址栏的站点权限中允许定位。'
      : error.code === 2 ? '设备暂时无法确定位置，请检查系统定位服务或改用地图选点。'
        : error.code === 3 ? '定位等待超时，请重试或改用地图选点。'
          : error.message || '请检查浏览器的位置权限。'
    tell(`定位失败：${reason} 当前坐标草稿已保留，可重试或地图/手工补位并填写原因。`, 'error')
  }, { enableHighAccuracy: true, timeout: 20000, maximumAge: 0 })
}

function simulateLocation() {
  if (!canUseFieldTools.value) return tell('请等待负责人发布有效计划后再模拟定位。', 'error')
  if (!selectedSitePoint.value) return tell('当前样点没有有效坐标，暂时不能模拟定位。', 'error')

  // 演示点放在计划样点东北方向约 3 米，使用 TEST 来源，避免被误认为设备 GPS。
  const longitude = selectedSitePoint.value[0] + 0.00002
  const latitude = selectedSitePoint.value[1] + 0.00002
  gps.longitude = longitude.toFixed(7)
  gps.latitude = latitude.toFixed(7)
  gps.rawLongitude = gps.longitude
  gps.rawLatitude = gps.latitude
  gps.accuracyM = '5'
  gps.measuredAt = new Date().toISOString()
  gps.source = 'TEST'
  gps.ready = true
  gps.hasGps = false
  gps.corrected = false
  gps.correctionReason = ''
  gps.sourceReason = '演示定位：根据当前计划样点生成约 3 米偏移坐标，不代表设备 GPS 实测。'
  tell('演示定位已生成，位置在当前计划样点附近。可以提交核验测试流程。', 'success')
}

function setMapPoint(point) {
  gps.longitude = String(Number(point[0]).toFixed(7)); gps.latitude = String(Number(point[1]).toFixed(7))
  gps.ready = true
  if (gps.hasGps) {
    gps.corrected = true
    gps.correctionReason = ''
  } else {
    if (gps.source !== 'MAP') gps.sourceReason = ''
    gps.source = 'MAP'
    gps.measuredAt = new Date().toISOString()
  }
}

function editCoordinate() {
  gps.ready = validWgs84(gps.longitude, gps.latitude)
  if (gps.hasGps) {
    const wasCorrected = gps.corrected
    gps.corrected = gps.longitude !== gps.rawLongitude || gps.latitude !== gps.rawLatitude
    if (gps.corrected && !wasCorrected) gps.correctionReason = ''
  } else {
    if (gps.source !== 'MANUAL') gps.sourceReason = ''
    gps.source = 'MANUAL'
    if (!gps.measuredAt) gps.measuredAt = new Date().toISOString()
  }
}

function selectSite(siteId) {
  if (!canUseFieldTools.value || !pointSites.value.some(site => String(site.siteId) === String(siteId))) return
  selectedSiteId.value = siteId
  lastCheck.value = null
}

function selectMedia(event, kind) {
  const files = [...(event.target.files || [])]
  const supported = files.filter(file => {
    if (kind === 'photo') return /\.(jpe?g|png|gif|webp)$/i.test(file.name || '')
    return /\.(mp3|wav|m4a|m4b|mp4|aac|ogg|oga|opus|webm|weba|flac|amr|aiff|aif)$/i.test(file.name || '')
  })
  if (supported.length !== files.length) {
    tell(kind === 'photo' ? '照片仅支持 JPG、PNG、GIF 或 WEBP。' : '音频仅支持 MP3、WAV、M4A、AAC、OGG、Opus、WebM、FLAC、AMR 或 AIFF。', 'error')
  }
  if (kind === 'photo') photoFiles.value = [...photoFiles.value, ...supported]
  else audioFiles.value = [...audioFiles.value, ...supported]
  mediaBySite[String(selectedSiteId.value)] = { photos: photoFiles.value, audio: audioFiles.value }
  event.target.value = ''
}

function removeMedia(kind, index) {
  if (kind === 'photo') photoFiles.value.splice(index, 1)
  else audioFiles.value.splice(index, 1)
  mediaBySite[String(selectedSiteId.value)] = { photos: photoFiles.value, audio: audioFiles.value }
}

function fileSize(file) {
  if (file.size < 1024 * 1024) return `${Math.max(1, Math.round(file.size / 1024))} KB`
  return `${(file.size / 1024 / 1024).toFixed(1)} MB`
}

async function saveObservationDraft() {
  if (uploadingMedia.value) return
  if (!selectedSite.value) return tell('请先选择一个计划样点。', 'error')
  if (selectedSite.value.arrivalResult !== 'PASSED') return tell('先完成该样点的 GPS 到达核验，才能保存现场采集草稿。', 'error')
  const siteId = String(selectedSite.value.siteId)
  const siteCode = selectedSite.value.code
  const selectedFiles = [...photoFiles.value, ...audioFiles.value]
  if (selectedFiles.length > 20) return tell('一次最多上传20个照片或音频文件。', 'error')
  const drafts = readObservationDrafts().filter(item => String(item.siteId) !== String(selectedSiteId.value))
  const draft = {
    siteId: selectedSiteId.value, code: selectedSite.value.code, name: selectedSite.value.name,
    observedAt: observation.observedAt || localDate(), habitat: observation.habitat.trim(),
    quantity: observation.quantity === '' ? null : Number(observation.quantity),
    behavior: observation.behavior.trim(), speciesName: observation.speciesName.trim() || '待鉴定',
    photoNames: photoFiles.value.map(file => file.name), audioNames: audioFiles.value.map(file => file.name),
    status: 'LOCAL_DRAFT', savedAt: new Date().toISOString()
  }
  drafts.push(draft)
  localStorage.setItem(observationStorageKey(), JSON.stringify(drafts))
  observationDrafts.value = drafts
  if (!selectedFiles.length) return tell('现场观察草稿已保存在此浏览器。照片或音频可在上方选择后再次保存并上传。', 'success')
  uploadingMedia.value = true
  try {
    const uploaded = await uploadSiteMedia(taskId.value, siteId, selectedFiles)
    taskMedia.value = [...uploaded, ...taskMedia.value]
    mediaBySite[siteId] = { photos: [], audio: [] }
    if (String(selectedSiteId.value) === siteId) {
      photoFiles.value = []
      audioFiles.value = []
    }
    tell('现场草稿已保存，' + uploaded.length + ' 个照片或音频已上传并关联到 ' + siteCode + '。', 'success')
  } catch (error) {
    tell('现场草稿已保存，但媒体上传失败：' + (error.message || '请检查文件格式后重试。'), 'error')
  } finally {
    uploadingMedia.value = false
  }
}

function focusObservation(siteId) {
  selectSite(siteId)
  document.getElementById('field-observation')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

watch(selectedSiteId, () => {
  if (selectedSiteId.value) loadObservationDraft()
})

async function savePosition() {
  if (!gps.ready || !validWgs84(gps.longitude, gps.latitude)) return tell('请先获取定位，或输入合法经纬度并在地图上确认。', 'error')
  if (!selectedSiteId.value) return tell('请先选择要核验的计划样点。', 'error')
  if ((gps.hasGps && gps.corrected && !gps.correctionReason.trim()) || (!gps.hasGps && !gps.sourceReason.trim())) return tell('地图补位或人工修正请填写原因。', 'error')
  recording.value = true
  try {
    const simulated = !gps.hasGps && gps.source === 'TEST'
    lastCheck.value = await recordPosition(taskId.value, {
      longitude: Number(gps.hasGps ? gps.rawLongitude : gps.longitude), latitude: Number(gps.hasGps ? gps.rawLatitude : gps.latitude),
      ...(gps.hasGps && gps.corrected ? { correctedLongitude: Number(gps.longitude), correctedLatitude: Number(gps.latitude), correctionReason: gps.correctionReason.trim() } : {}),
      accuracyM: gps.hasGps || simulated ? Number(gps.accuracyM) : null,
      measuredAt: gps.measuredAt || new Date().toISOString(), source: gps.hasGps ? 'GPS' : gps.source, siteId: selectedSiteId.value,
      ...(!simulated ? { correctionReason: gps.hasGps ? (gps.corrected ? gps.correctionReason.trim() : null) : gps.sourceReason.trim() } : {}),
      originalPayload: {
        client: 'senzhi-web', source: gps.hasGps ? 'GPS' : gps.source,
        capturedAt: gps.measuredAt || null, coordinateSystem: 'WGS84', simulated,
        ...(simulated ? { note: gps.sourceReason } : {})
      }
    })
    tell(lastCheck.value.reason, lastCheck.value.result === 'PASSED' ? 'success' : 'info')
    await load()
  } catch (error) { tell(error.message || '保存定位失败。', 'error') }
  finally { recording.value = false }
}

async function submitException() {
  if (!exceptionForm.reason.trim()) return tell('请说明现场遇到的问题。', 'error')
  submittingException.value = true
  try {
    await applyFieldException(taskId.value, { siteId: selectedSiteId.value || null, positionId: lastCheck.value?.positionId || null, ...exceptionForm })
    exceptionForm.reason = ''
    tell('现场情况已提交给任务负责人。', 'success')
    await load()
  } catch (error) { tell(error.message || '提交现场情况失败。', 'error') }
  finally { submittingException.value = false }
}
</script>

<template>
  <div class="page-stack field-page">
    <header class="view-heading"><div><span class="eyebrow">{{ isDroneTask ? '无人机执行' : '外业执行' }} · {{ context?.taskNo || '调查任务' }}</span><h1>{{ isDroneTask ? '无人机巡查任务' : '地面现场任务' }}</h1><p>{{ isDroneTask ? '无人机任务的飞行计划和架次记录在独立模块中管理。' : '获取设备位置后选择计划样点，系统会自动判断到达范围与定位精度。' }}</p></div><div class="heading-actions"><RouterLink v-if="isDroneTask" class="secondary-button" :to="`/execution/tasks/${taskId}/flights`">无人机架次</RouterLink><RouterLink v-if="canSubmit" class="primary-button" :to="`/execution/tasks/${taskId}/submission`">提交成果</RouterLink><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '刷新中…' : '刷新进度' }}</button></div></header>
    <p v-if="message" class="feedback-banner" :class="`feedback-${messageKind}`" role="status">{{ message }}</p>

    <section class="surface-card field-status-card">
      <div class="field-status-head"><div><span class="eyebrow">执行状态</span><h2>{{ statusLabel(progress?.taskStatus) }}</h2><p v-if="progress?.taskStatus === 'COMPLETED'">负责人已通过成果验收，任务已完成。</p><p v-else-if="progress?.taskStatus === 'NEEDS_CORRECTION'">负责人已退回成果，请按验收意见补充记录后重新提交。</p><p v-else-if="progress?.taskStatus === 'PENDING_START'">可先获取 GPS 和选择样点；点击“开始任务”后即可提交到达核验。</p><p v-else-if="progress?.executionId">本次执行已建立</p><p v-else>负责人发布计划后即可开始执行</p></div><button v-if="progress?.taskStatus === 'PENDING_START'" class="primary-button" :disabled="starting || !progress?.planId" @click="startTask">{{ starting ? '正在开始…' : '开始任务' }}</button><span v-else-if="isRunning" class="running-pill"><i />执行中</span><span v-else-if="progress?.taskStatus === 'NEEDS_CORRECTION'" class="running-pill">可以补充记录</span><span v-else-if="progress?.taskStatus === 'COMPLETED'" class="running-pill">已验收完成</span></div>
      <div v-if="!isDroneTask" class="site-progress"><div class="progress-copy"><span>必到样点核验</span><strong>{{ progress?.passedSiteCount ?? 0 }}<small> / {{ progress?.requiredSiteCount ?? 0 }}</small></strong></div><div class="progress-track"><i :style="{ width: `${completion}%` }" /></div><span class="progress-caption">{{ progress?.requiredSiteCount ? `${completion}%` : '暂无必到样点' }}</span></div>
    </section>

    <section v-if="isDroneTask" class="surface-card field-card">
      <div class="card-title"><div><span class="eyebrow">无人机模块</span><h2>飞行架次与巡查记录</h2></div></div>
      <p class="section-intro">无人机任务无需地面 GPS 样点核验。请进入架次模块登记起降时间、飞行结果和现场异常。</p>
      <RouterLink class="primary-button drone-module-link" :to="`/execution/tasks/${taskId}/flights`">打开无人机架次记录 →</RouterLink>
    </section>

    <div v-if="!isDroneTask" class="ground-check-layout">
      <section class="surface-card field-card ground-map-card">
        <div class="card-title"><div><span class="eyebrow">现场定位 · WGS84</span><h2>任务地图</h2></div><span v-if="selectedSite" class="site-count">{{ selectedSite.code }}</span></div>
        <CoordinateMapPicker :model-value="[gps.longitude, gps.latitude]" :plan-sites="progress?.sites ?? []" :selected-site-id="selectedSiteId" :focus-point="selectedSitePoint" @select-site="selectSite" @update:model-value="setMapPoint" />
      </section>

      <section class="surface-card field-card check-summary-card">
        <div class="card-title"><div><span class="eyebrow">{{ selectedSite?.code || '计划样点' }} · 现场核验</span><h2>{{ selectedSite?.name || '选择一个计划样点' }}</h2></div><span class="step-number">01</span></div>
        <label class="field-label">核验计划样点<select :value="selectedSiteId" class="form-control" :disabled="!canUseFieldTools || !pointSites.length" @change="selectSite($event.target.value)"><option value="" disabled>选择一个样点</option><option v-for="site in pointSites" :key="site.siteId" :value="site.siteId">{{ site.code }} · {{ site.name }}{{ site.mustVisit ? '（必到）' : '' }}</option></select></label>
        <div class="coordinate-comparison"><div><span>计划位置 · WGS84</span><strong>{{ selectedSitePoint ? `${selectedSitePoint[0].toFixed(6)}, ${selectedSitePoint[1].toFixed(6)}` : '计划点尚未设置' }}</strong></div><div><span>当前位置 · WGS84</span><strong>{{ gps.ready ? `${Number(gps.longitude).toFixed(6)}, ${Number(gps.latitude).toFixed(6)}` : '尚未定位' }}</strong></div></div>
        <div class="gps-action-row"><button class="primary-button" :disabled="!canUseFieldTools || locating" @click="captureLocation">{{ locating ? '正在定位…' : gps.hasGps ? '↻ 刷新 GPS 位置' : '⌖ 获取设备 GPS' }}</button><button type="button" class="secondary-button" :disabled="!canUseFieldTools || !selectedSitePoint || recording" @click="simulateLocation">⌖ 演示定位到样点附近</button><span v-if="progress?.taskStatus === 'PENDING_START'" class="action-help">可先定位，开始任务后提交核验。</span></div>
        <div v-if="gps.hasGps" class="gps-ready"><span class="gps-signal">⌖</span><div><strong>GPS 已获取 · 精度 {{ Math.round(Number(gps.accuracyM)) }} 米</strong><small>定位时间 {{ formatDate(gps.measuredAt) }} · 原始点 {{ Number(gps.rawLongitude).toFixed(6) }}, {{ Number(gps.rawLatitude).toFixed(6) }}</small></div></div>
        <div v-if="gps.ready && gps.source === 'TEST' && !gps.hasGps" class="gps-ready demo-location-ready"><span class="gps-signal">演</span><div><strong>演示定位 · 非 GPS 实测 · 模拟精度 5 米</strong><small>{{ formatDate(gps.measuredAt) }} · {{ gps.sourceReason }}</small></div></div>
        <div class="field-coordinate-grid"><label class="field-label">经度 longitude<input v-model="gps.longitude" class="form-control" type="number" min="-180" max="180" step="0.0000001" placeholder="WGS84 经度" @input="editCoordinate" /></label><label class="field-label">纬度 latitude<input v-model="gps.latitude" class="form-control" type="number" min="-90" max="90" step="0.0000001" placeholder="WGS84 纬度" @input="editCoordinate" /></label></div>
        <div v-if="!gps.hasGps || gps.corrected" class="coordinate-reason"><label v-if="gps.hasGps" class="field-label">人工修正原因<textarea v-model.trim="gps.correctionReason" class="form-control" rows="2" maxlength="1000" placeholder="原始 GPS 点会保留；修正位置不会自动通过核验" /></label><label v-else class="field-label">位置补位原因<textarea v-model.trim="gps.sourceReason" class="form-control" rows="2" maxlength="1000" placeholder="GPS 不可用时，说明为何改用地图或手工输入" /></label></div>
        <button class="primary-button wide-action" :disabled="recording || !canRecord || !gps.ready || !selectedSiteId" @click="savePosition">{{ recording ? '正在核验…' : '提交核验当前位置' }}</button>
        <p v-if="progress?.taskStatus === 'PENDING_START'" class="workflow-hint">先点击上方“开始任务”，再提交到达核验。</p>
        <p v-else-if="!canRecord && progress?.taskStatus !== 'COMPLETED'" class="workflow-hint">当前状态为“{{ statusLabel(progress?.taskStatus) }}”，暂时不能提交到达核验。</p>
        <article v-if="lastCheck" class="check-result" :class="lastCheck.result === 'PASSED' ? 'check-passed' : 'check-failed'"><div class="check-result-heading"><strong>{{ lastCheck.result === 'PASSED' ? '到达核验通过' : '本次定位未通过核验' }}</strong><span>{{ lastCheck.result === 'PASSED' ? '✓' : '!' }}</span></div><p>{{ lastCheck.reason }}</p><small>距离 {{ lastCheck.distanceM ?? '—' }} 米 / 到达半径 {{ selectedSite?.arrivalRadiusM ?? '—' }} 米 · 定位精度 {{ lastCheck.accuracyM ?? '—' }} 米</small></article>
        <p v-if="!gps.hasGps" class="map-adjust-hint">也可以点击左侧地图取点或拖动标记；地图选点会标记为人工补位。</p>
      </section>
    </div>

    <section v-if="!isDroneTask" class="surface-card field-card field-progress-table">
      <div class="card-title"><div><span class="eyebrow">点位清单</span><h2>计划点位进度</h2></div><span class="site-count">{{ pointSites.length }} 个</span></div>
      <div v-if="pointSites.length" class="table-scroll"><table><thead><tr><th>点位</th><th>执行人</th><th>定位状态</th><th>材料要求</th><th>操作</th></tr></thead><tbody>
        <tr v-for="site in pointSites" :key="site.siteId" :class="{ 'table-row-selected': String(selectedSiteId) === String(site.siteId) }"><td><strong>{{ site.code }} · {{ site.name }}</strong><small>{{ site.mustVisit ? '必到点位' : '非必到点位' }} · 半径 {{ site.arrivalRadiusM ?? 50 }} 米</small></td><td>当前执行人员</td><td><span class="result-chip" :class="`result-${site.arrivalResult?.toLowerCase()}`">{{ resultLabel(site.arrivalResult) }}</span><small v-if="site.lastDistanceM != null">距离 {{ site.lastDistanceM }} 米</small></td><td>照片 {{ site.minPhotos ?? 0 }} 张 · 音频 {{ site.minAudio ?? 0 }} 条<small v-if="observationDrafts.some(item => String(item.siteId) === String(site.siteId))">本机草稿已保存</small></td><td><button type="button" class="link-action" @click="focusObservation(site.siteId)">{{ String(selectedSiteId) === String(site.siteId) ? '填写采集' : '切换样点' }}</button></td></tr>
      </tbody></table></div>
      <div v-else class="empty-state field-empty"><strong>还没有可执行点位</strong><span>任务负责人发布计划后，点位会显示在这里。</span></div>
    </section>

    <section v-if="!isDroneTask" id="field-observation" class="surface-card field-card observation-card">
      <div class="card-title"><div><span class="eyebrow">现场材料 · {{ selectedSite?.code || '请选择样点' }}</span><h2>新增现场观察</h2></div><span v-if="selectedSite" class="result-chip" :class="selectedSite.arrivalResult === 'PASSED' ? 'result-passed' : 'result-failed'">{{ resultLabel(selectedSite.arrivalResult) }}</span></div>
      <p class="section-intro">到达核验通过后填写观察。物种不确定时保留“待鉴定”，不用强行选择物种。</p>
      <div v-if="selectedSite" class="observation-form-grid">
        <label class="field-label">观察日期<input v-model="observation.observedAt" class="form-control" type="date" /></label>
        <label class="field-label">暂定物种<input v-model.trim="observation.speciesName" class="form-control" maxlength="160" placeholder="待鉴定" /></label>
        <label class="field-label">数量<input v-model.number="observation.quantity" class="form-control" type="number" min="0" step="1" placeholder="可留空" /></label>
        <label class="field-label">生境<textarea v-model.trim="observation.habitat" class="form-control" maxlength="1000" rows="2" placeholder="例如：林下阴湿，叶片清晰" /></label>
        <label class="field-label observation-wide">行为说明<textarea v-model.trim="observation.behavior" class="form-control" maxlength="2000" rows="3" placeholder="记录行为、调查条件或补充观察" /></label>
        <div class="media-picker observation-wide">
          <label class="media-select">＋ 添加照片<input type="file" accept=".jpg,.jpeg,.png,.gif,.webp" multiple @change="selectMedia($event, 'photo')" /></label>
          <span>{{ selectedSitePhotos.length + photoFiles.length }} / {{ selectedSite.minPhotos ?? 0 }} 张照片要求</span>
          <div v-if="photoFiles.length" class="media-file-list"><div v-for="(file,index) in photoFiles" :key="`${file.name}-${file.lastModified}`"><span>▧</span><strong>{{ file.name }}</strong><small>{{ fileSize(file) }}</small><button type="button" @click="removeMedia('photo', index)">移除</button></div></div>
          <div v-if="selectedSitePhotos.length" class="uploaded-media-list"><figure v-for="media in selectedSitePhotos" :key="media.fileId"><img :src="media.contentUrl" :alt="media.originalName" /><a :href="media.contentUrl" target="_blank" rel="noopener">{{ media.originalName }}</a></figure></div>
          <small v-if="!photoFiles.length && !selectedSitePhotos.length && selectedObservationDraft?.photoNames?.length" class="saved-media-note">旧草稿只保存了文件名，文件本体未上传；请重新选择照片并保存上传。</small>
        </div>
        <div class="media-picker observation-wide">
          <label class="media-select">＋ 添加音频<input type="file" accept=".mp3,.wav,.m4a,.m4b,.mp4,.aac,.ogg,.oga,.opus,.webm,.weba,.flac,.amr,.aiff,.aif" multiple @change="selectMedia($event, 'audio')" /></label>
          <span>{{ selectedSiteAudio.length + audioFiles.length }} / {{ selectedSite.minAudio ?? 0 }} 条音频要求</span>
          <div v-if="audioFiles.length" class="media-file-list"><div v-for="(file,index) in audioFiles" :key="`${file.name}-${file.lastModified}`"><span>♫</span><strong>{{ file.name }}</strong><small>{{ fileSize(file) }}</small><button type="button" @click="removeMedia('audio', index)">移除</button></div></div>
          <div v-if="selectedSiteAudio.length" class="uploaded-media-list"><figure v-for="media in selectedSiteAudio" :key="media.fileId"><audio controls preload="none" :src="media.contentUrl" /><a :href="media.contentUrl" target="_blank" rel="noopener">{{ media.originalName }}</a></figure></div>
          <small v-if="!audioFiles.length && !selectedSiteAudio.length && selectedObservationDraft?.audioNames?.length" class="saved-media-note">旧草稿只保存了文件名，文件本体未上传；请重新选择音频并保存上传。</small>
        </div>
        <div v-if="selectedSite.arrivalResult !== 'PASSED'" class="draft-blocked observation-wide">该点位尚未通过 GPS 到达核验，现场采集草稿不能作为完成证据。请先完成核验，或提交现场例外由负责人处理。</div>
        <div class="draft-note observation-wide"><strong>{{ selectedObservationDraft ? '本机草稿已保存' : '尚未保存采集草稿' }}</strong><span>观察文字保存在此浏览器；点击保存时，所选照片和音频会上传并关联当前计划点，成果提交页可查看已上传媒体。</span></div>
        <button type="button" class="primary-button observation-wide" :disabled="!canRecord || selectedSite.arrivalResult !== 'PASSED' || uploadingMedia" @click="saveObservationDraft">{{ uploadingMedia ? '正在保存并上传…' : '保存采集草稿并上传媒体' }}</button>
      </div>
      <div v-else class="empty-state field-empty"><strong>先选择计划点位</strong><span>在上方点位进度表选择一个样点。</span></div>
    </section>

    <section v-if="!isDroneTask" class="surface-card field-card exception-card">
      <div class="card-title"><div><span class="eyebrow">步骤 02</span><h2>报告现场情况</h2></div></div>
      <p class="section-intro">遇到无法到达、天气影响或材料不足时，向负责人提交说明。处理结果会保留在任务记录中。</p>
      <form class="exception-form" @submit.prevent="submitException">
        <label class="field-label">情况类型<select v-model="exceptionForm.exceptionType" class="form-control"><option value="ARRIVAL_BLOCKED">无法按计划到达</option><option value="SITE_UNREACHABLE">样点无法进入</option><option value="WEATHER">天气影响</option><option value="MATERIAL_SHORTAGE">材料不足</option><option value="OTHER">其他情况</option></select></label>
        <label class="field-label">现场说明<textarea v-model.trim="exceptionForm.reason" class="form-control" required maxlength="2000" rows="3" placeholder="描述现场情况和已经采取的处理方式" /></label>
        <div class="exception-options"><label><input v-model="exceptionForm.waiveArrival" type="checkbox" />申请免除该点位到达要求</label><label><input v-model="exceptionForm.waiveMaterial" type="checkbox" />申请免除对应材料要求</label></div>
        <button class="primary-button" :disabled="submittingException || !canRecord">{{ submittingException ? '正在提交…' : '提交现场情况' }}</button>
      </form>
      <div class="exception-history"><h3>已提交的现场情况</h3><p v-if="!exceptions.length" class="subtle-text">当前没有现场情况记录。</p><article v-for="item in exceptions" :key="item.exceptionId" class="exception-history-row"><div><strong>{{ exceptionLabel(item.exceptionType) }}</strong><p>{{ item.reason }}</p><small>提交于 {{ formatDate(item.createdAt) }}</small><small v-if="item.reviewNote">负责人意见：{{ item.reviewNote }}</small></div><span class="result-chip" :class="`status-${item.status?.toLowerCase()}`">{{ statusLabel(item.status) }}</span></article></div>
    </section>
  </div>
</template>

<style scoped>
.view-heading,.field-status-head,.card-title,.check-result-heading{display:flex;align-items:center;justify-content:space-between;gap:16px}.view-heading{align-items:flex-end}.view-heading h1{margin:4px 0}.view-heading p,.section-intro{margin:6px 0 0;color:#7d8a81;font-size:12px}.secondary-button{padding:9px 13px;border:1px solid #d9e3da;border-radius:8px;background:#fff;color:#456b51;font-size:11px;font-weight:600}.secondary-button:hover{background:#f2f7f2}.field-status-card,.field-card{padding:20px;border:1px solid #e5eae4;border-radius:14px;background:#fff}.field-status-head h2{margin:4px 0 2px;font-size:19px}.field-status-head p{margin:0;color:#89958c;font-size:11px}.running-pill{display:flex;align-items:center;gap:7px;padding:7px 10px;border-radius:99px;background:#eaf4eb;color:#32764b;font-size:10px}.running-pill i{width:6px;height:6px;border-radius:50%;background:#3c995d}.site-progress{display:grid;grid-template-columns:115px minmax(90px,1fr) 66px;align-items:center;gap:14px;margin-top:18px;padding-top:15px;border-top:1px solid #edf1ed}.progress-copy span,.progress-copy strong{display:block}.progress-copy span{color:#7f8b82;font-size:10px}.progress-copy strong{margin-top:2px;font-size:16px}.progress-copy small{color:#a1aaa4;font-size:10px;font-weight:400}.progress-caption{text-align:right;color:#8b968e;font-size:10px}.field-columns{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1fr);gap:15px}.card-title{align-items:flex-start}.card-title h2{margin:4px 0 0;font-size:16px}.step-number,.site-count{display:grid;place-items:center;width:32px;height:32px;border-radius:10px;background:#eef4ef;color:#4f7e5c;font-size:10px;font-weight:700}.site-count{width:auto;height:auto;padding:6px 9px;font-weight:500}.gps-action-row{display:flex;flex-wrap:wrap;gap:8px;margin:16px 0}.primary-button{padding:10px 14px;border-radius:8px;background:#267248;color:#fff;font-size:11px;font-weight:600}.primary-button:hover{background:#1a5e39}.gps-ready{display:flex;align-items:center;gap:10px;margin:13px 0;padding:11px;border:1px solid #d9e9dc;border-radius:9px;background:#f1f8f2}.gps-signal{display:grid;place-items:center;width:30px;height:30px;border-radius:9px;background:#dcefe0;color:#2c814c;font-size:17px}.gps-ready div{display:grid;flex:1;gap:2px}.gps-ready strong{font-size:11px}.gps-ready small{color:#7f8c82;font-size:10px}.field-label{display:grid;gap:6px;margin:13px 0;color:#65746a;font-size:11px;font-weight:600}.form-control{width:100%;padding:10px 11px;border:1px solid #dce4dc;border-radius:8px;background:#fff;color:#34483a;outline:none;font-size:11px}.form-control:focus{border-color:#6caa82;box-shadow:0 0 0 3px #4e9c6920}.wide-action{width:100%;margin-top:2px}.check-result{margin-top:14px;padding:12px;border-radius:9px}.check-passed{background:#edf7ef;color:#276c42}.check-failed{background:#fff4e6;color:#96611c}.check-result-heading strong{font-size:12px}.check-result-heading span{display:grid;place-items:center;width:21px;height:21px;border-radius:50%;background:#ffffffb0;font-size:12px}.check-result p{margin:5px 0;color:#57695d;font-size:11px}.check-result small{color:#859087;font-size:9px}.field-site-list{margin-top:14px}.field-site-row{display:flex;align-items:center;gap:10px;padding:12px 0;border-top:1px solid #eef1ed}.site-state-icon{display:grid;place-items:center;flex:none;width:25px;height:25px;border-radius:50%;background:#eff2ef;color:#929d95;font-size:12px}.site-state-passed{background:#e6f3e8;color:#2c7949}.site-state-failed{background:#fff0eb;color:#a74d41}.field-site-copy{display:grid;flex:1;gap:3px}.field-site-copy strong{font-size:11px}.field-site-copy small{color:#89948d;font-size:9px}.result-chip{padding:5px 8px;border-radius:99px;background:#f0f2ef;color:#76837a;font-size:9px;white-space:nowrap}.result-passed{background:#e9f4eb;color:#31754a}.result-failed{background:#fff0ec;color:#a34d41}.field-empty{margin-top:14px}.exception-card{display:grid;gap:14px}.exception-form{display:grid;grid-template-columns:1fr 1.4fr;gap:4px 15px;align-items:start}.exception-form .field-label:nth-child(2){grid-row:span 2}.exception-form textarea{resize:vertical}.exception-options{display:grid;gap:7px;margin:10px 0;color:#76837a;font-size:10px}.exception-options label{display:flex;align-items:center;gap:7px}.exception-form>button{align-self:end}.exception-history{padding-top:14px;border-top:1px solid #edf1ed}.exception-history h3{margin:0 0 8px;font-size:12px}.exception-history-row{display:flex;justify-content:space-between;gap:14px;padding:12px 0;border-top:1px solid #eef1ed}.exception-history-row strong{font-size:11px}.exception-history-row p{margin:4px 0;color:#68766e;font-size:11px}.exception-history-row small{display:block;margin-top:4px;color:#919b94;font-size:9px}.feedback-banner{margin:0;padding:11px 13px;border-radius:9px;background:#eef4ef;color:#597260;font-size:11px}.feedback-error{background:#fff0ec;color:#a1473c}.feedback-success{background:#eaf5ec;color:#2f7549}.feedback-info{background:#eef3f8;color:#577596}@media(max-width:800px){.field-columns{grid-template-columns:1fr}.exception-form{grid-template-columns:1fr}.exception-form .field-label:nth-child(2){grid-row:auto}}@media(max-width:520px){.view-heading{align-items:flex-start;flex-direction:column}.site-progress{grid-template-columns:92px minmax(60px,1fr)}.progress-caption{grid-column:1/-1;text-align:left}.field-site-row{align-items:flex-start;flex-wrap:wrap}.field-site-copy{min-width:calc(100% - 40px)}.result-chip{margin-left:35px}}
</style>

<style scoped>
.heading-actions{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
</style>

<style scoped>
.ground-check-layout{display:grid;grid-template-columns:minmax(0,1.03fr) minmax(390px,.97fr);gap:15px;align-items:start}.ground-map-card,.check-summary-card,.field-progress-table,.observation-card{min-width:0}.ground-map-card :deep(.map-host){height:clamp(380px,48vh,560px);min-height:360px}.check-summary-card{display:grid;gap:3px}.coordinate-comparison{display:grid;gap:9px;margin:10px 0 4px}.coordinate-comparison>div{display:grid;gap:5px;padding:11px 12px;border:1px solid #e8ede8;border-radius:9px;background:#fafcf9}.coordinate-comparison span,.coordinate-comparison strong{font-variant-numeric:tabular-nums}.coordinate-comparison span{color:#849087;font-size:10px}.coordinate-comparison strong{color:#304a37;font-size:12px}.check-summary-card .gps-action-row{align-items:center}.check-summary-card .field-coordinate-grid{gap:9px}.field-progress-table,.observation-card{padding:19px}.table-scroll{margin-top:15px;overflow:auto}.field-progress-table table{width:100%;min-width:700px;border-collapse:collapse;text-align:left}.field-progress-table th{padding:10px 11px;background:#edf3e9;color:#49624f;font-size:10px}.field-progress-table td{padding:10px 11px;border-bottom:1px solid #edf0ec;color:#5d6b61;font-size:10px}.field-progress-table td strong,.field-progress-table td small{display:block}.field-progress-table td strong{color:#314735;font-size:11px}.field-progress-table td small{margin-top:4px;color:#909a92;font-size:9px}.field-progress-table tbody tr:last-child td{border-bottom:0}.field-progress-table .table-row-selected{background:#f6faf5}.link-action{padding:5px 7px;border:0;background:transparent;color:#34734a;font-size:10px;font-weight:600;cursor:pointer}.observation-card{display:grid;gap:8px}.observation-form-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:2px 14px;margin-top:4px}.observation-wide{grid-column:1/-1}.observation-form-grid textarea{resize:vertical}.media-picker{display:grid;grid-template-columns:max-content 1fr;align-items:center;gap:9px 12px;margin:7px 0}.media-select{position:relative;display:inline-flex;align-items:center;justify-content:center;min-height:36px;padding:8px 12px;overflow:hidden;border:1px solid #d4e0d5;border-radius:8px;background:#fff;color:#3f7250;font-size:10px;font-weight:600;cursor:pointer}.media-select:hover{background:#f4f8f3}.media-select input{position:absolute;inset:0;width:100%;height:100%;opacity:0;cursor:pointer}.media-picker>span{color:#7e8c81;font-size:10px}.media-file-list,.flight-image-list{display:grid;gap:6px;grid-column:1/-1}.media-file-list>div,.flight-image-list>div{display:flex;align-items:center;gap:9px;padding:8px 10px;border:1px solid #e9eeea;border-radius:8px;background:#fafcf9}.media-file-list>div>span,.flight-image-list>div>span{color:#588163}.media-file-list strong,.flight-image-list strong{flex:1;overflow:hidden;color:#43574a;font-size:10px;text-overflow:ellipsis;white-space:nowrap}.media-file-list small,.flight-image-list small{color:#919a93;font-size:9px;white-space:nowrap}.media-file-list button,.flight-image-list button{padding:4px 6px;border:0;background:transparent;color:#a45247;font-size:9px;cursor:pointer}.saved-media-note{grid-column:1/-1;color:#a27637;font-size:9px;line-height:1.5}.draft-note,.draft-blocked{display:grid;gap:4px;padding:11px 12px;border-radius:8px}.draft-note{background:#f1f6f1;color:#3d6145}.draft-note strong{font-size:10px}.draft-note span,.draft-blocked{font-size:10px;line-height:1.6}.draft-note span{color:#77867b}.draft-blocked{background:#fff4e8;color:#99652c}.observation-card .primary-button:disabled{opacity:.48;cursor:not-allowed}
@media(max-width:1000px){.ground-check-layout{grid-template-columns:1fr}.ground-map-card :deep(.map-host){height:420px}}
@media(max-width:620px){.field-progress-table,.observation-card,.ground-map-card,.check-summary-card{padding:14px}.observation-form-grid{grid-template-columns:1fr}.observation-wide{grid-column:auto}.media-picker{grid-template-columns:1fr}.media-file-list{grid-column:auto}.ground-map-card :deep(.map-host){height:340px;min-height:300px}}
</style>

<style scoped>
.field-coordinate-grid{display:grid;grid-template-columns:1fr 1fr;gap:12px}
.coordinate-reason{margin-top:2px}
.coordinate-reason textarea{min-height:62px;resize:vertical}
.action-help,.workflow-hint{color:#728378;font-size:10px;line-height:1.5}
.workflow-hint{margin:8px 0 0;padding:9px 11px;border-radius:8px;background:#f2f6f1}
.site-row-selected{background:#f5faf5}
.site-select-button{padding:0;border:0;background:transparent;text-align:left;cursor:pointer}
.site-select-button:hover strong,.site-select-button[aria-pressed="true"] strong{color:#267248}
.site-select-button:disabled{cursor:default}
@media(max-width:520px){.field-coordinate-grid{grid-template-columns:1fr}}
</style>

<style scoped>
.uploaded-media-list{grid-column:1/-1;display:grid;grid-template-columns:repeat(auto-fill,minmax(135px,1fr));gap:9px}
.uploaded-media-list figure{display:grid;gap:6px;min-width:0;margin:0;padding:8px;border:1px solid #e5ebe5;border-radius:8px;background:#fff}
.uploaded-media-list img{width:100%;height:92px;border-radius:5px;object-fit:cover}
.uploaded-media-list audio{width:100%;min-width:0}
.uploaded-media-list a{overflow-wrap:anywhere;color:#34724a;font-size:10px;text-decoration:none}
.uploaded-media-list a:hover{text-decoration:underline}
</style>
