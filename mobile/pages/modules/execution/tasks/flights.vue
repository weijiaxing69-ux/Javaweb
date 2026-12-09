<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { createFlightRecord, getFlightMedia, getFlightRecords, startExecution, uploadFlightMedia } from '../../../../services/execution/flights.js'

const taskId = ref('')
const loading = ref(false)
const saving = ref(false)
const starting = ref(false)
const message = ref('')
const flights = ref([])
const mediaPaths = ref([])
const form = ref({ flightNo: '', startedAt: '', endedAt: '', description: '', exceptionNote: '' })

function notify(text, type = 'none') {
  message.value = text
  if (type !== 'none') uni.showToast({ title: text, icon: type, duration: 2200 })
}

async function loadFlights() {
  if (!taskId.value) return notify('缺少任务编号')
  loading.value = true
  try {
    const rows = await getFlightRecords(taskId.value)
    flights.value = await Promise.all(rows.map(async flight => ({
      ...flight,
      media: await getFlightMedia(taskId.value, flight.flightId).catch(() => [])
    })))
    notify(`已读取 ${flights.value.length} 条架次记录`)
  } catch (error) {
    flights.value = []
    notify(error.message || '读取架次记录失败')
  } finally {
    loading.value = false
  }
}

function chooseImages() {
  uni.chooseImage({
    count: 9,
    sizeType: ['compressed', 'original'],
    success: result => { mediaPaths.value = [...mediaPaths.value, ...(result.tempFilePaths || [])] },
    fail: error => notify(`选择影像失败：${error.errMsg || '请重试'}`)
  })
}

async function startTask() {
  if (starting.value || !taskId.value) return
  starting.value = true
  try {
    const execution = await startExecution(taskId.value)
    notify(`执行已开始，批次 ${execution.executionId}`, 'success')
    await loadFlights()
  } catch (error) {
    notify(error.message || '开始执行失败')
  } finally {
    starting.value = false
  }
}

async function saveFlight() {
  if (saving.value || loading.value || !taskId.value) return
  if (!form.value.flightNo.trim() || !form.value.startedAt || !form.value.endedAt || !form.value.description.trim()) {
    return notify('请填写架次编号、起止时间和现场说明')
  }
  saving.value = true
  try {
    const flight = await createFlightRecord(taskId.value, { ...form.value })
    if (mediaPaths.value.length) await uploadFlightMedia(taskId.value, flight.flightId, mediaPaths.value)
    mediaPaths.value = []
    form.value = { flightNo: '', startedAt: '', endedAt: '', description: '', exceptionNote: '' }
    notify('架次记录已保存', 'success')
    await loadFlights()
  } catch (error) {
    notify(error.message || '保存架次记录失败')
  } finally {
    saving.value = false
  }
}

onLoad(options => {
  taskId.value = String(options?.taskId || '')
  loadFlights()
})
</script>

<template>
  <view class="page">
    <view class="title">无人机架次记录</view>
    <view class="meta">任务 {{ taskId || '未提供' }}</view>
    <view v-if="message" class="notice">{{ message }}</view>
    <view class="card">
      <view class="section-title">执行批次</view>
      <view class="hint">开始前需要有已发布计划。演示环境会按当前外业身份记录执行批次。</view>
      <button class="action primary" :disabled="starting" @tap="startTask">{{ starting ? '正在开始…' : '开始任务执行' }}</button>
    </view>
    <view class="card">
      <view class="section-title">登记已完成架次</view>
      <view class="hint">执行编号、操作人和任务归属由服务端确定。时间请使用 YYYY-MM-DDTHH:mm:ss 格式。</view>
      <input v-model="form.flightNo" class="input" maxlength="48" placeholder="架次编号，如 F01" />
      <input v-model="form.startedAt" class="input" placeholder="开始时间 2026-12-02T14:00:00" />
      <input v-model="form.endedAt" class="input" placeholder="结束时间 2026-12-02T14:30:00" />
      <textarea v-model="form.description" class="textarea" maxlength="4000" auto-height placeholder="现场说明" />
      <textarea v-model="form.exceptionNote" class="textarea" maxlength="4000" auto-height placeholder="异常说明（可选）" />
      <button class="action" @tap="chooseImages">选择原始影像</button>
      <view v-if="mediaPaths.length" class="hint">已选择 {{ mediaPaths.length }} 张影像，保存架次时一起上传。</view>
      <button class="action primary" :disabled="saving || loading" @tap="saveFlight">{{ saving ? '保存中…' : '保存架次' }}</button>
    </view>
    <view class="card">
      <view class="section-head"><view class="section-title">架次历史</view><button class="small-button" :disabled="loading" @tap="loadFlights">刷新</button></view>
      <view v-if="flights.length === 0" class="hint">当前没有架次记录。</view>
      <view v-for="flight in flights" :key="flight.flightId" class="flight-row">
        <view class="row-title">{{ flight.flightNo }} <text>操作人 {{ flight.operatorId }}</text></view>
        <view class="time">{{ flight.startedAt }} — {{ flight.endedAt }}</view>
        <view>{{ flight.description }}</view>
        <view v-if="flight.exceptionNote" class="exception">异常：{{ flight.exceptionNote }}</view>
        <view v-if="flight.media?.length" class="time">原始影像：{{ flight.media.map(item => item.originalName).join('、') }}</view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.page{padding:18px 16px 36px;color:#24362d}.title{font-size:24px;font-weight:700}.meta{margin:6px 0 14px;color:#607267;font-size:13px;word-break:break-all}.notice,.hint{padding:11px 12px;margin:10px 0;background:#edf3ee;border-radius:7px;color:#4b6653;font-size:13px;line-height:1.5}.card{margin:12px 0;padding:14px;background:#fff;border:1px solid #dce6dd;border-radius:9px}.section-title{font-size:17px;font-weight:700}.section-head,.row-title{display:flex;align-items:center;justify-content:space-between;gap:8px}.small-button{margin:0;padding:3px 12px;font-size:12px;background:#e5efe6;color:#225d3e}.input,.textarea{box-sizing:border-box;width:100%;min-height:42px;margin:6px 0;padding:10px;border:1px solid #cedbd0;border-radius:6px;background:#fff;font-size:14px}.textarea{min-height:76px;line-height:1.5}.action{margin:8px 0 0;background:#edf2ee;color:#225d3e}.primary{background:#225d3e;color:white}.flight-row{padding:12px 0;border-top:1px solid #e1e9e2;font-size:13px;line-height:1.6}.row-title{font-weight:700}.row-title text,.time{font-weight:400;color:#607267;font-size:12px;word-break:break-all}.exception{color:#a44037}
</style>
