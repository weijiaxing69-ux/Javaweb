<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getSample, listSamples } from '../../api/recognition/samples.js'
import { createObservation, getObservation, updateObservation } from '../../api/recognition/observations.js'

const route = useRoute()
const router = useRouter()
const editing = computed(() => Boolean(route.params.observationId))
const samples = ref([])
const busy = ref(false)
const error = ref('')
const form = reactive({
  speciesId: '',
  provisionalName: '',
  observedAt: '',
  habitat: '',
  quantity: '',
  description: '',
  longitude: '',
  latitude: '',
  locationSource: 'MANUAL',
  publicRegion: '',
  workAreaId: '',
  executionId: '',
  siteId: '',
  flightId: '',
  identifyTaskId: '',
  visibility: 'PRIVATE',
  sampleIds: []
})

async function loadSamples() {
  const data = await listSamples({ page: 1, pageSize: 100 })
  samples.value = data.items
}

async function loadObservation() {
  if (!editing.value) return
  const item = await getObservation(route.params.observationId)
  Object.assign(form, {
    speciesId: item.speciesId || '',
    provisionalName: item.provisionalName || '',
    observedAt: item.observedAt?.slice(0, 16) || '',
    habitat: item.habitat,
    quantity: item.quantity ?? '',
    description: item.description || '',
    longitude: item.longitude ?? '',
    latitude: item.latitude ?? '',
    locationSource: item.locationSource,
    publicRegion: item.publicRegion || '',
    workAreaId: item.workAreaId || '',
    executionId: item.executionId || '',
    siteId: item.siteId || '',
    flightId: item.flightId || '',
    identifyTaskId: item.identifyTaskId || '',
    visibility: item.visibility,
    sampleIds: item.sampleIds
  })
}

async function load() {
  try {
    await Promise.all([loadSamples(), loadObservation()])
  } catch (cause) {
    error.value = cause.message
  }
}

function coordinatesValid() {
  const hasLongitude = form.longitude !== ''
  const hasLatitude = form.latitude !== ''
  if (hasLongitude !== hasLatitude) return false
  if (!hasLongitude) return true
  const longitude = Number(form.longitude)
  const latitude = Number(form.latitude)
  return longitude >= -180 && longitude <= 180 && latitude >= -90 && latitude <= 90
}

async function save() {
  busy.value = true
  error.value = ''
  try {
    if (!coordinatesValid()) throw new Error('经纬度必须成对填写，并处于 WGS84 合法范围')
    const data = { ...form, observedAt: form.observedAt ? `${form.observedAt}:00` : '' }
    const saved = editing.value
      ? await updateObservation(route.params.observationId, data)
      : await createObservation(data)
    router.push(`/recognition/observations/${saved.observationId}`)
  } catch (cause) {
    error.value = cause.message
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <p><RouterLink to="/recognition/observations">← 返回观察列表</RouterLink></p>
  <h1>{{ editing ? '编辑观察' : '新建观察' }}</h1>
  <p v-if="error" class="error">{{ error }}</p>
  <form class="form-grid" @submit.prevent="save">
    <label>物种 ID <input v-model="form.speciesId" inputmode="numeric" placeholder="待鉴定可留空"></label>
    <label>暂定名称 <input v-model="form.provisionalName" placeholder="例如：不清楚的小鸟"></label>
    <label>观察时间 <input v-model="form.observedAt" required type="datetime-local"></label>
    <label>生境 <input v-model="form.habitat" required placeholder="例如：阔叶林"></label>
    <label>数量 <input v-model="form.quantity" min="0" step="0.01" type="number"></label>
    <label>经度 <input v-model="form.longitude" inputmode="decimal" placeholder="WGS84"></label>
    <label>纬度 <input v-model="form.latitude" inputmode="decimal" placeholder="WGS84"></label>
    <label>位置来源
      <select v-model="form.locationSource">
        <option value="GPS">GPS</option><option value="SYSTEM">系统定位</option>
        <option value="MAP">地图选点</option><option value="MANUAL">手动输入</option><option value="TEST">测试模拟</option>
      </select>
    </label>
    <label>公开行政区 <input v-model="form.publicRegion" placeholder="不填写精确坐标时使用"></label>
    <label>作业区 ID <input v-model="form.workAreaId" inputmode="numeric"></label>
    <label>执行编号 <input v-model="form.executionId" inputmode="numeric"></label>
    <label>计划点编号 <input v-model="form.siteId" inputmode="numeric"></label>
    <label>识别任务 ID <input v-model="form.identifyTaskId" inputmode="numeric"></label>
    <label>可见范围
      <select v-model="form.visibility">
        <option value="PRIVATE">仅自己</option><option value="ORG">同单位</option><option value="PUBLIC">公开（审核后）</option>
      </select>
    </label>
    <label>观察说明
      <textarea v-model="form.description" placeholder="行为、形态特征、补充材料等"></textarea>
    </label>
    <fieldset class="checkbox-list">
      <legend>关联我的样本</legend>
      <label v-for="sample in samples" :key="sample.sampleId">
        <input v-model="form.sampleIds" :value="sample.sampleId" type="checkbox">
        {{ sample.sampleId }} · {{ sample.speciesId || '待鉴定' }} · {{ sample.mediaType }}
      </label>
      <span v-if="!samples.length" class="muted">暂无样本，可先填写暂定名称和说明</span>
    </fieldset>
    <div class="actions">
      <button :disabled="busy" type="submit">{{ busy ? '保存中…' : '保存草稿' }}</button>
      <RouterLink to="/recognition/observations">取消</RouterLink>
    </div>
  </form>
</template>
