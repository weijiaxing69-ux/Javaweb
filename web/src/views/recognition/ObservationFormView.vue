<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getSample, listSamples } from '../../api/recognition/samples.js'
import { createObservation, getObservation, updateObservation } from '../../api/recognition/observations.js'
import { fieldwork } from '../../api/fieldwork/index.js'
import { getExecutionProgress } from '../../api/execution/flights.js'
import { knowledge } from '../../api/knowledge/index.js'
import BackLink from '../../components/common/BackLink.vue'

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

// 关联任务改为下拉选择：作业人员不需要手记执行编号与计划点编号。
const myTasks = ref([])
const workAreas = ref([])
const planSites = ref([])
const selectedTask = ref('')
const speciesOptions = ref([])
const speciesKnown = computed(() => speciesOptions.value.some(item => String(item.id) === String(form.speciesId)))
const speciesNames = computed(() => Object.fromEntries(speciesOptions.value.map(item => [String(item.id), item.nameZh])))

/** 样本行显示物种中文名，没鉴定时显示“待鉴定”。 */
function sampleSpecies(sample) {
  if (!sample.speciesId) return '待鉴定'
  return speciesNames.value[String(sample.speciesId)] || `物种 #${sample.speciesId}`
}

async function loadSpeciesOptions() {
  try {
    speciesOptions.value = await knowledge('/species/options')
  } catch {
    speciesOptions.value = []
  }
}

async function loadOptions() {
  const [taskPage, areaPage] = await Promise.all([
    fieldwork('/tasks?pageSize=100'),
    fieldwork('/work-areas?pageSize=100')
  ])
  myTasks.value = taskPage.items ?? []
  workAreas.value = areaPage.items ?? []
}

/** 选中任务后自动带出作业区、执行批次和计划点。 */
async function applyTask(taskId) {
  form.executionId = ''
  form.siteId = ''
  planSites.value = []
  if (!taskId) return
  try {
    const context = await fieldwork(`/tasks/${taskId}/planning-context`)
    if (context?.workArea?.id) form.workAreaId = context.workArea.id
    const progress = await getExecutionProgress(taskId).catch(() => null)
    if (progress) {
      form.executionId = progress.executionId ?? ''
      planSites.value = (progress.sites ?? []).filter(site => site.siteType === 'POINT')
    }
  } catch {
    // 任务没有计划或无权读取时保持手填，不阻断保存。
  }
}

async function load() {
  try {
    await Promise.all([loadSamples(), loadObservation(), loadOptions(), loadSpeciesOptions()])
    if (route.query.taskId) {
      selectedTask.value = String(route.query.taskId)
      await applyTask(selectedTask.value)
    }
    if (route.query.workAreaId && !form.workAreaId) form.workAreaId = String(route.query.workAreaId)
    if (route.query.siteId && !form.siteId) form.siteId = String(route.query.siteId)
    if (route.query.executionId && !form.executionId) form.executionId = String(route.query.executionId)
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
  <div class="page-narrow">
    <BackLink to="/recognition/observations" label="返回观察列表" />

    <header class="page-head">
      <p class="eyebrow">OBSERVATION</p>
      <h1>{{ editing ? '编辑观察' : '新建观察' }}</h1>
      <p class="page-desc">记录物种、时间、位置与附件；关联任务后会自动带出作业区、计划点与执行批次。</p>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>

    <form class="form-grid" @submit.prevent="save">
      <h2 class="form-section-title">基本信息</h2>
      <label>
        物种
        <select v-model="form.speciesId">
          <option value="">待鉴定（暂时不确定物种）</option>
          <option v-for="species in speciesOptions" :key="species.id" :value="species.id">{{ species.nameZh }}{{ species.scientificName ? ` · ${species.scientificName}` : '' }}</option>
          <option v-if="form.speciesId && !speciesKnown" :value="form.speciesId">物种 #{{ form.speciesId }}（图鉴未收录）</option>
        </select>
        <span class="form-note">物种不确定时保持“待鉴定”，用暂定名称和说明记录线索</span>
      </label>
      <label>暂定名称 <input v-model="form.provisionalName" placeholder="例如：不清楚的小鸟"></label>
      <label>观察时间 <input v-model="form.observedAt" required type="datetime-local"></label>
      <label>生境 <input v-model="form.habitat" required placeholder="例如：阔叶林"></label>
      <label>数量 <input v-model="form.quantity" min="0" step="0.01" type="number" placeholder="可选"></label>
      <label>
        可见范围
        <select v-model="form.visibility">
          <option value="PRIVATE">仅自己</option>
          <option value="ORG">同单位</option>
          <option value="PUBLIC">公开（审核后）</option>
        </select>
      </label>

      <h2 class="form-section-title">位置信息</h2>
      <label>经度（WGS84）<input v-model="form.longitude" inputmode="decimal" placeholder="例如 116.350000"></label>
      <label>纬度（WGS84）<input v-model="form.latitude" inputmode="decimal" placeholder="例如 40.010000"></label>
      <label>
        位置来源
        <select v-model="form.locationSource">
          <option value="GPS">GPS</option>
          <option value="SYSTEM">系统定位</option>
          <option value="MAP">地图选点</option>
          <option value="MANUAL">手动输入</option>
          <option value="TEST">测试模拟</option>
        </select>
      </label>
      <label>公开行政区 <input v-model="form.publicRegion" placeholder="不填写精确坐标时使用"></label>

      <h2 class="form-section-title">任务与识别关联</h2>
      <p class="form-note">均为可选；选择任务后会自动带出作业区、计划点与执行批次。</p>
      <label>
        关联任务
        <select v-model="selectedTask" @change="applyTask(selectedTask)">
          <option value="">不关联任务</option>
          <option v-for="task in myTasks" :key="task.id" :value="task.id">{{ task.taskNo }} · {{ task.name }}</option>
        </select>
      </label>
      <label>
        作业区
        <select v-model="form.workAreaId">
          <option value="">不关联作业区</option>
          <option v-for="area in workAreas" :key="area.id" :value="area.id">{{ area.name }}</option>
        </select>
      </label>
      <label>
        计划点
        <select v-model="form.siteId">
          <option value="">不指定计划点</option>
          <option v-for="site in planSites" :key="site.siteId" :value="site.siteId">{{ site.code }} · {{ site.name }}</option>
        </select>
      </label>
      <label>执行批次 <input :value="form.executionId" readonly placeholder="选择任务后自动带出"></label>
      <label>识别任务 ID <input v-model="form.identifyTaskId" inputmode="numeric" placeholder="可选"></label>

      <h2 class="form-section-title">说明与附件</h2>
      <label class="full">
        观察说明
        <textarea v-model="form.description" rows="4" placeholder="行为、形态特征、补充材料等"></textarea>
      </label>
      <fieldset class="checkbox-list">
        <legend>关联我的样本</legend>
        <label v-for="sample in samples" :key="sample.sampleId">
          <input v-model="form.sampleIds" :value="sample.sampleId" type="checkbox">
          #{{ sample.sampleId }} · {{ sampleSpecies(sample) }} · {{ sample.mediaType === 'AUDIO' ? '音频' : '图像' }}
        </label>
        <span v-if="!samples.length" class="muted">暂无样本，可先填写暂定名称和说明</span>
      </fieldset>

      <div class="actions">
        <button :disabled="busy" type="submit">{{ busy ? '保存中…' : '保存草稿' }}</button>
      </div>
    </form>
  </div>
</template>
