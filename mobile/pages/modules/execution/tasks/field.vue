<script setup>
import { computed, reactive, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import {
  applyFieldException, getExecutionProgress, getFieldExceptions, getFieldObservations,
  recordPosition, reviewFieldException, saveFieldObservation, startExecution, uploadObservationMedia
} from '../../../../services/execution/flights.js'

const taskId = ref('')
const progress = ref(null)
const exceptions = ref([])
const observations = ref([])
const mediaPaths = ref([])
const loading = ref(false)
const starting = ref(false)
const recording = ref(false)
const applying = ref(false)
const savingObservation = ref(false)
const message = ref('')
const lastCheck = ref(null)
const reviewNote = ref('')
const form = reactive({ siteId: '', longitude: '', latitude: '', accuracyM: '', source: 'GPS', measuredAt: '' })
const exceptionForm = reactive({ exceptionType: 'ARRIVAL_BLOCKED', reason: '', waiveArrival: true, waiveMaterial: false })
const observationForm = reactive({ provisionalName: '待鉴定', observedAt: '', habitat: '', quantity: '1', description: '' })

const pointSites = computed(() => (progress.value?.sites ?? []).filter(site => site.siteType === 'POINT'))
const isRunning = computed(() => progress.value?.taskStatus === 'RUNNING')
const selectedSite = computed(() => pointSites.value.find(site => site.siteId === form.siteId))

function notify(text, type = 'none') {
  message.value = text
  if (type !== 'none') uni.showToast({ title: text, icon: type, duration: 2200 })
}

async function load() {
  if (!taskId.value) return notify('缺少任务编号')
  loading.value = true
  try {
    const [nextProgress, nextExceptions, nextObservations] = await Promise.all([
      getExecutionProgress(taskId.value), getFieldExceptions(taskId.value), getFieldObservations(taskId.value)
    ])
    progress.value = nextProgress
    exceptions.value = nextExceptions
    observations.value = nextObservations
    if (!form.siteId && pointSites.value.length) {
      form.siteId = pointSites.value.find(site => site.mustVisit)?.siteId || pointSites.value[0].siteId
    }
    notify('任务执行进度已更新')
  } catch (error) {
    notify(error.message || '读取现场执行信息失败')
  } finally { loading.value = false }
}

async function startTask() {
  if (starting.value || !taskId.value) return
  starting.value = true
  try {
    await startExecution(taskId.value)
    notify('任务已开始，可以记录 GPS 并核验到达', 'success')
    await load()
  } catch (error) { notify(error.message || '开始任务失败') }
  finally { starting.value = false }
}

function captureLocation() {
  uni.getLocation({
    type: 'wgs84',
    altitude: false,
    isHighAccuracy: true,
    highAccuracyExpireTime: 12000,
    success: location => {
      form.longitude = Number(location.longitude).toFixed(7)
      form.latitude = Number(location.latitude).toFixed(7)
      form.accuracyM = Number(location.accuracy ?? 0).toFixed(1)
      form.source = 'GPS'
      form.measuredAt = new Date().toISOString()
      notify(`GPS 已获取，定位误差约 ${form.accuracyM} 米`, 'success')
    },
    fail: error => notify(`获取定位失败：${error.errMsg || '请检查小程序的位置权限'}`)
  })
}

function useDemoPosition() {
  if (taskId.value !== '9001') return
  form.longitude = '116.3170000'; form.latitude = '40.0050000'; form.accuracyM = '8'
  form.source = 'TEST'; form.measuredAt = new Date().toISOString()
  notify('已填入本地演示坐标；该 TEST 来源仅在 member6-demo 配置开放')
}

async function savePosition() {
  if (recording.value || !form.longitude || !form.latitude) return notify('请先获取 GPS 或填入演示坐标')
  recording.value = true
  try {
    lastCheck.value = await recordPosition(taskId.value, {
      longitude: Number(form.longitude), latitude: Number(form.latitude),
      accuracyM: form.accuracyM === '' ? null : Number(form.accuracyM),
      measuredAt: form.measuredAt || new Date().toISOString(), source: form.source,
      siteId: form.siteId || null,
      originalPayload: { client: 'wechat-mini-program', coordinateSystem: 'WGS84', source: form.source }
    })
    notify(lastCheck.value.reason, lastCheck.value.result === 'PASSED' ? 'success' : 'none')
    await load()
  } catch (error) { notify(error.message || '保存定位失败') }
  finally { recording.value = false }
}

async function submitException() {
  if (applying.value || !exceptionForm.reason.trim()) return notify('请填写例外原因')
  applying.value = true
  try {
    await applyFieldException(taskId.value, {
      siteId: form.siteId || null, positionId: lastCheck.value?.positionId || null,
      ...exceptionForm
    })
    exceptionForm.reason = ''
    notify('例外申请已提交，等待负责人处理', 'success')
    await load()
  } catch (error) { notify(error.message || '提交例外申请失败') }
  finally { applying.value = false }
}

function reviewException(item, decision) {
  if (!reviewNote.value.trim()) return notify('请先填写处理意见')
  uni.showModal({
    title: decision === 'APPROVED' ? '批准例外申请' : '拒绝例外申请',
    content: `确认处理申请 ${item.exceptionId}？`,
    success: async result => {
      if (!result.confirm) return
      try {
        await reviewFieldException(taskId.value, item.exceptionId, { decision, reviewNote: reviewNote.value.trim() })
        reviewNote.value = ''
        notify(decision === 'APPROVED' ? '申请已批准' : '申请已拒绝', 'success')
        await load()
      } catch (error) { notify(error.message || '处理申请失败') }
    }
  })
}

function selectSite(event) {
  const site = pointSites.value[Number(event.detail.value)]
  if (site) {
    form.siteId = site.siteId
    lastCheck.value = null
  }
}

function chooseObservationPhotos() {
  uni.chooseImage({
    count: 9,
    sizeType: ['compressed', 'original'],
    success: result => { mediaPaths.value = [...mediaPaths.value, ...(result.tempFilePaths || [])] },
    fail: error => notify(`选择照片失败：${error.errMsg || '请重试'}`)
  })
}

function chooseObservationAudio() {
  if (typeof uni.chooseMessageFile !== 'function') return notify('当前环境暂不支持选择音频文件')
  uni.chooseMessageFile({
    count: 1,
    type: 'file',
    extension: ['mp3', 'wav', 'm4a', 'aac'],
    success: result => {
      const files = result.tempFiles || []
      if (files[0]?.path) mediaPaths.value = [...mediaPaths.value, files[0].path]
    },
    fail: error => notify(`选择音频失败：${error.errMsg || '请重试'}`)
  })
}

async function saveObservation() {
  if (savingObservation.value) return
  if (!form.siteId) return notify('请先选择走查点')
  if (!observationForm.habitat.trim()) return notify('请填写现场生境')
  if (lastCheck.value?.result !== 'PASSED' && selectedSite.value?.arrivalResult !== 'PASSED') {
    return notify('该点位尚未通过到达核验，暂不能保存现场观察')
  }
  savingObservation.value = true
  try {
    const saved = await saveFieldObservation(taskId.value, form.siteId, observationForm)
    if (mediaPaths.value.length) {
      await uploadObservationMedia(taskId.value, saved.id, mediaPaths.value)
    }
    mediaPaths.value = []
    observationForm.provisionalName = '待鉴定'
    observationForm.habitat = ''
    observationForm.quantity = '1'
    observationForm.description = ''
    notify('现场观察与附件已保存', 'success')
    await load()
  } catch (error) { notify(error.message || '保存现场观察失败') }
  finally { savingObservation.value = false }
}

function openPlan() {
  uni.navigateTo({ url: `/pages/modules/execution/tasks/plan?taskId=${encodeURIComponent(taskId.value)}` })
}

function openFlights() {
  uni.navigateTo({ url: `/pages/modules/execution/tasks/flights?taskId=${encodeURIComponent(taskId.value)}` })
}

onLoad(async options => {
  taskId.value = String(options?.taskId || '')
  await load()
})
</script>

<template>
  <view class="page">
    <view class="title">现场执行与 GPS 核验</view>
    <view class="meta">任务 {{ taskId || '未提供' }}　·　状态 {{ progress?.taskStatus || '载入中' }}</view>
    <view class="entry-actions">
      <button class="small-button" @tap="openPlan">任务计划</button>
      <button class="small-button" @tap="openFlights">无人机架次</button>
      <button class="small-button" :disabled="loading" @tap="load">刷新</button>
    </view>
    <view v-if="message" class="notice">{{ message }}</view>

    <view class="card">
      <view class="card-title">任务进度</view>
      <view class="hint">已核验必到样点：{{ progress?.passedSiteCount ?? 0 }} / {{ progress?.requiredSiteCount ?? 0 }}</view>
      <view class="meter"><view :style="{ width: `${progress?.requiredSiteCount ? progress.passedSiteCount / progress.requiredSiteCount * 100 : 0}%` }" /></view>
      <button class="action primary" :disabled="starting || isRunning" @tap="startTask">{{ starting ? '正在开始…' : isRunning ? '任务执行中' : '开始任务执行' }}</button>
      <view v-if="!progress?.sites?.length" class="hint">发布计划后，计划点会显示在这里。</view>
      <view v-for="site in progress?.sites || []" :key="site.siteId" class="site-row">
        <view><strong>{{ site.code }} · {{ site.name }}</strong><text>{{ site.mustVisit ? '必到' : '可选' }} · {{ site.siteType === 'POINT' ? '样点' : '样线' }}</text></view>
        <view class="pill" :class="site.arrivalResult === 'PASSED' ? 'passed' : site.arrivalResult === 'FAILED' ? 'failed' : ''">{{ site.arrivalResult === 'PASSED' ? '已通过' : site.arrivalResult === 'FAILED' ? '未通过' : '未核验' }}</view>
        <view v-if="site.lastDistanceM != null" class="distance">距离 {{ site.lastDistanceM }} 米</view>
      </view>
    </view>

    <view class="card">
      <view class="card-title">记录位置并核验到达</view>
      <view class="hint">只有任务开始后可以记录。演示端按当前计划计算距离、范围和精度，并把 GPS 及核验结果保存到后端。</view>
      <button class="action primary" :disabled="!isRunning" @tap="captureLocation">获取设备 GPS</button>
      <button v-if="taskId === '9001'" class="action" :disabled="!isRunning" @tap="useDemoPosition">填入演示坐标</button>
      <picker :range="pointSites" range-key="name" @change="selectSite">
        <view class="picker">核验样点：{{ selectedSite ? `${selectedSite.code} · ${selectedSite.name}` : '只保存位置，不核验样点' }}　点击选择</view>
      </picker>
      <view class="field-grid">
        <label>经度<input v-model="form.longitude" class="input" type="digit" placeholder="WGS84 经度" /></label>
        <label>纬度<input v-model="form.latitude" class="input" type="digit" placeholder="WGS84 纬度" /></label>
        <label>定位误差（米）<input v-model="form.accuracyM" class="input" type="digit" placeholder="设备返回值" /></label>
        <label>定位来源<input class="input" :value="form.source" disabled /></label>
      </view>
      <button class="action primary" :disabled="!isRunning || recording" @tap="savePosition">{{ recording ? '正在保存…' : '保存定位并核验' }}</button>
      <view v-if="lastCheck" class="check-result" :class="lastCheck.result === 'PASSED' ? 'passed' : 'failed'">
        {{ lastCheck.result }}：{{ lastCheck.reason }}<text v-if="lastCheck.distanceM != null">；距离 {{ lastCheck.distanceM }} 米</text>
      </view>
    </view>

    <view class="card">
      <view class="card-title">现场例外申请与处理</view>
      <view class="hint">无法到点、天气阻碍或材料不足时提交申请；负责人填写意见后批准或拒绝。</view>
      <picker :range="['ARRIVAL_BLOCKED', 'SITE_UNREACHABLE', 'WEATHER', 'MATERIAL_SHORTAGE', 'OTHER']" @change="exceptionForm.exceptionType = ['ARRIVAL_BLOCKED', 'SITE_UNREACHABLE', 'WEATHER', 'MATERIAL_SHORTAGE', 'OTHER'][Number($event.detail.value)]">
        <view class="picker">例外类型：{{ exceptionForm.exceptionType }}　点击切换</view>
      </picker>
      <textarea v-model="exceptionForm.reason" class="textarea" auto-height maxlength="2000" placeholder="说明现场情况和申请原因" />
      <label class="check"><switch :checked="exceptionForm.waiveArrival" @change="exceptionForm.waiveArrival = Boolean($event.detail.value)" />申请豁免到达要求</label>
      <label class="check"><switch :checked="exceptionForm.waiveMaterial" @change="exceptionForm.waiveMaterial = Boolean($event.detail.value)" />申请豁免材料要求</label>
      <button class="action primary" :disabled="!isRunning || applying" @tap="submitException">提交例外申请</button>
      <view v-if="exceptions.length" class="section-title">申请记录</view>
      <view v-for="item in exceptions" :key="item.exceptionId" class="exception-row">
        <strong>{{ item.exceptionType }} · {{ item.status }}</strong>
        <text>{{ item.reason }}</text>
        <text v-if="item.reviewNote">处理意见：{{ item.reviewNote }}</text>
        <view v-if="item.status === 'PENDING'" class="review-box">
          <textarea v-model="reviewNote" class="textarea" auto-height maxlength="2000" placeholder="负责人处理意见" />
          <view class="review-actions"><button class="small-button approve" @tap="reviewException(item, 'APPROVED')">批准</button><button class="small-button reject" @tap="reviewException(item, 'REJECTED')">拒绝</button></view>
        </view>
      </view>
      <view v-if="exceptions.length === 0" class="hint">当前没有例外申请。</view>
    </view>

    <view class="card">
      <view class="card-title">现场观察与媒体样本</view>
      <view class="hint">通过到达核验后记录观察。物种不确定时保留“待鉴定”，照片和音频会关联到本次任务与计划点。</view>
      <input v-model="observationForm.provisionalName" class="input" placeholder="暂定物种；不确定可填待鉴定" />
      <input v-model="observationForm.quantity" class="input" type="number" placeholder="数量" />
      <input v-model="observationForm.habitat" class="input" placeholder="生境（必填）" />
      <textarea v-model="observationForm.description" class="textarea" auto-height maxlength="2000" placeholder="行为说明或现场备注" />
      <view class="review-actions">
        <button class="small-button" @tap="chooseObservationPhotos">选择照片</button>
        <button class="small-button" @tap="chooseObservationAudio">选择音频</button>
      </view>
      <view v-if="mediaPaths.length" class="hint">已选择 {{ mediaPaths.length }} 个附件，保存观察时一起上传。</view>
      <button class="action primary" :disabled="!isRunning || savingObservation" @tap="saveObservation">{{ savingObservation ? '保存与上传中…' : '保存观察与附件' }}</button>
      <view v-if="observations.length" class="section-title">已保存观察</view>
      <view v-for="item in observations" :key="item.id" class="exception-row">
        <strong>{{ item.provisionalName || '待鉴定' }} · {{ item.status }}</strong>
        <text>{{ item.habitat }} · 数量 {{ item.quantity ?? '未填' }}</text>
        <text>{{ item.description }}</text>
        <text>附件 {{ item.media?.length || 0 }} 个 · 坐标系 {{ item.coordinateSystem || 'WGS84' }}</text>
      </view>
      <view v-if="observations.length === 0" class="hint">暂无现场观察记录。</view>
    </view>
  </view>
</template>

<style scoped>
.page{padding:18px 16px 36px;color:#24362d}.title{font-size:23px;font-weight:700}.meta{margin:6px 0;color:#607267;font-size:13px;word-break:break-all}.entry-actions,.review-actions{display:flex;flex-wrap:wrap;gap:8px;margin:10px 0}.small-button{margin:0;padding:4px 13px;font-size:12px;background:#e5efe6;color:#225d3e}.notice,.hint{padding:10px 12px;margin:10px 0;background:#edf3ee;border-radius:7px;color:#4b6653;font-size:13px;line-height:1.5}.card{margin:12px 0;padding:14px;background:#fff;border:1px solid #dce6dd;border-radius:9px}.card-title,.section-title{font-size:17px;font-weight:700}.meter{height:8px;margin:9px 0 12px;background:#e5ece6;border-radius:8px;overflow:hidden}.meter view{height:100%;background:#31814e}.action{margin:8px 0 0;background:#edf2ee;color:#225d3e}.primary{background:#225d3e;color:#fff}.picker,.input,.textarea{box-sizing:border-box;width:100%;min-height:42px;margin:7px 0;padding:10px;border:1px solid #cedbd0;border-radius:6px;background:#fff;font-size:14px}.picker{color:#45624c}.field-grid{display:grid;grid-template-columns:1fr 1fr;gap:8px}.field-grid label{font-size:12px;color:#617166}.site-row{display:grid;grid-template-columns:1fr auto;gap:5px;padding:11px 0;border-top:1px solid #e4ebe5}.site-row text,.exception-row text{display:block;margin-top:4px;color:#617166;font-size:12px;line-height:1.5}.pill{align-self:center;padding:4px 8px;border-radius:12px;background:#edf2ee;font-size:11px}.passed{color:#21653d!important;background:#e8f5eb}.failed{color:#9a3d35!important;background:#fff0ef}.distance{grid-column:1/-1;color:#617166;font-size:12px}.check-result{margin-top:10px;padding:10px;border-radius:6px;font-size:13px;line-height:1.5}.exception-row{padding:11px 0;border-top:1px solid #e4ebe5}.review-box{margin-top:8px}.approve{background:#e5f3e8;color:#21653d}.reject{background:#fff0ef;color:#9a3d35}.check{display:flex;align-items:center;gap:8px;padding:5px 0;font-size:13px}.textarea{min-height:72px;line-height:1.5}
</style>
