<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { createRecord, listRecords, updateRecord } from '../../api/execution/records.js'
import { listObservations, saveObservation as saveObservationRecord, uploadObservationMedia } from '../../api/execution/media.js'
import { parseGeometry, validWgs84 } from '../../utils/coordinates.js'
import CoordinateMapPicker from './CoordinateMapPicker.vue'
import AreaTaskMap from './AreaTaskMap.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const context = ref(null)
const plan = ref(null)
const sites = ref([])
const execution = ref(null)
const positions = ref([])
const checks = ref([])
const exceptions = ref([])
const selectedSiteId = ref('')
const loading = ref(false)
const saving = ref(false)
const locating = ref(false)
const message = ref('')
const messageKind = ref('info')
const userId = sessionStorage.getItem('senzhi-user-id') || ''
const location = reactive({ point: [], source: 'MANUAL', accuracyM: '', measuredAt: '', rawPoint: [], correctedPoint: [], correctionReason: '' })
const exceptionForm = reactive({ exceptionType: 'ARRIVAL_BLOCKED', reason: '', waiveArrival: false, waiveMaterial: false })
const observation = reactive({ observedAt: '', speciesName: '待鉴定', habitat: '', quantity: '', behavior: '' })
const observations = ref([])
const observationFiles = ref([])
const observationFileInput = ref(null)
const observationProgress = ref(0)
const uploadingObservation = ref(false)
const activeObservationId = ref('')
const activeObservationSiteId = ref('')

function tell(text, kind = 'info') { message.value = text; messageKind.value = kind }
function isFlag(value) { return value === true || value === 1 || value === '1' }
function parseJson(value) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') { try { return JSON.parse(value) } catch { return {} } }
  return {}
}
function pointGeometry(geometry) {
  const value = parseGeometry(geometry)
  return value?.type === 'Point' && Array.isArray(value.coordinates) ? value.coordinates.map(Number) : null
}
function insideRing(point, ring) {
  let inside = false
  for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
    const [x1, y1] = ring[i] || []
    const [x2, y2] = ring[j] || []
    const crosses = (y1 > point[1]) !== (y2 > point[1]) && point[0] < ((x2 - x1) * (point[1] - y1)) / ((y2 - y1) || Number.EPSILON) + x1
    if (crosses) inside = !inside
  }
  return inside
}
function insideBoundary(point, geometry) {
  const value = parseGeometry(geometry)
  if (!point) return false
  const polygons = value?.type === 'Polygon' ? [value.coordinates || []] : value?.type === 'MultiPolygon' ? value.coordinates || [] : []
  return polygons.some(rings => rings.length > 0 && insideRing(point, rings[0]) && !rings.slice(1).some(ring => insideRing(point, ring)))
}
function distanceMeters(first, second) {
  const radians = number => number * Math.PI / 180
  const lat1 = radians(first[1]), lat2 = radians(second[1])
  const dLat = lat2 - lat1, dLon = radians(second[0] - first[0])
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) ** 2
  return 6371008.8 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
}

const selectedSite = computed(() => sites.value.find(site => String(site.id) === String(selectedSiteId.value)) || null)
const workBoundary = computed(() => parseGeometry(plan.value?.areaSnapshot?.workAreaBoundary))
const scopeBoundary = computed(() => parseGeometry(plan.value?.areaSnapshot?.scopeBoundary || workBoundary.value))
const taskBoundary = computed(() => parseGeometry(plan.value?.areaSnapshot?.taskBoundary || plan.value?.areaSnapshot?.boundary || scopeBoundary.value))
const planMapSites = computed(() => sites.value.map(site => ({ ...site, siteId: site.id, geometry: parseGeometry(site.geometry) })))
const actualPositions = computed(() => positions.value.map(position => {
  const check = checks.value.find(item => String(item.position_id) === String(position.id))
  const site = sites.value.find(item => String(item.id) === String(check?.site_id))
  return {
    code: site?.code || '', longitude: position.raw_longitude, latitude: position.raw_latitude, source: position.source,
    correctedLongitude: position.corrected_longitude, correctedLatitude: position.corrected_latitude
  }
}))
const latestCheckBySite = computed(() => {
  const result = new Map()
  for (const check of checks.value) if (!result.has(String(check.site_id))) result.set(String(check.site_id), check)
  return result
})
const siteProgress = computed(() => sites.value.map(site => ({ ...site, latestCheck: latestCheckBySite.value.get(String(site.id)) || null })))
function arrivalExceptionApproved(siteId) {
  return exceptions.value.some(item => item.status === 'APPROVED' && (item.waive_arrival === true || Number(item.waive_arrival) === 1) && (item.site_id == null || String(item.site_id) === String(siteId)))
}
const passedMustVisitCount = computed(() => siteProgress.value.filter(site => site.site_type === 'POINT' && isFlag(site.must_visit) && (site.latestCheck?.result === 'PASSED' || arrivalExceptionApproved(site.id))).length)
const requiredCount = computed(() => siteProgress.value.filter(site => site.site_type === 'POINT' && isFlag(site.must_visit)).length)
const selectedDistance = computed(() => {
  const measured = location.source === 'GPS' ? location.rawPoint : location.point
  const planned = pointGeometry(selectedSite.value?.geometry)
  return measured?.length === 2 && planned?.length === 2 ? Math.round(distanceMeters(measured, planned)) : null
})
const locationSourceLabel = computed(() => ({ GPS: '设备 GPS', SYSTEM: '系统定位', MAP: '地图选点', MANUAL: '手工输入', TEST: '演示模拟（TEST）' }[location.source] || location.source))

async function load() {
  if (!taskId.value) return tell('缺少任务 ID。', 'error')
  loading.value = true
  errorMessageReset()
  try {
    const [planRows, executionRows] = await Promise.all([listRecords('task_plan'), listRecords('field_execution')])
    const taskPlans = planRows.filter(row => String(row.task_id) === taskId.value)
      .sort((a, b) => Number(b.version_no) - Number(a.version_no))
    const activePlan = taskPlans.find(row => row.status === 'PUBLISHED')
    if (!activePlan) throw new Error('该任务还没有已发布计划，现场执行不能开始。')
    const rawPlan = { ...activePlan, areaSnapshot: parseJson(activePlan.area_snapshot), requirements: parseJson(activePlan.requirements), taskSnapshot: parseJson(activePlan.task_snapshot) }
    const [allSites, allExecutions] = await Promise.all([listRecords('plan_site'), Promise.resolve(executionRows)])
    const planSites = allSites.filter(site => String(site.plan_id) === String(activePlan.id)).sort((a, b) => Number(a.order_no) - Number(b.order_no))
    const currentExecution = allExecutions.find(item => String(item.task_id) === taskId.value && String(item.plan_id) === String(activePlan.id)) || null
    context.value = {
      taskId: taskId.value,
      taskNo: rawPlan.taskSnapshot.taskNo || rawPlan.taskSnapshot.task_no || `任务 ${taskId.value}`,
      executionMethod: rawPlan.taskSnapshot.executionMethod || rawPlan.taskSnapshot.execution_method || route.query.method || 'GROUND',
      workAreaName: rawPlan.areaSnapshot.workAreaName || '作业区'
    }
    plan.value = rawPlan
    sites.value = planSites.map(site => ({ ...site, must_visit: isFlag(site.must_visit) }))
    execution.value = currentExecution
    selectedSiteId.value = planSites.find(site => site.site_type === 'POINT' && isFlag(site.must_visit))?.id?.toString() || planSites.find(site => site.site_type === 'POINT')?.id?.toString() || ''
    if (currentExecution) {
      const [allPositions, allChecks, allExceptions] = await Promise.all([listRecords('position_record'), listRecords('arrival_check'), listRecords('field_exception')])
      positions.value = allPositions.filter(row => String(row.execution_id) === String(currentExecution.id)).sort((a, b) => Number(b.id) - Number(a.id))
      checks.value = allChecks.filter(row => String(row.execution_id) === String(currentExecution.id)).sort((a, b) => Number(b.id) - Number(a.id))
      exceptions.value = allExceptions.filter(row => String(row.execution_id) === String(currentExecution.id)).sort((a, b) => Number(b.id) - Number(a.id))
      observations.value = await listObservations(taskId.value, currentExecution.id)
    } else {
      positions.value = []; checks.value = []; exceptions.value = []; observations.value = []
    }
    activateObservationForSite()
  } catch (error) {
    context.value = null; plan.value = null; sites.value = []; execution.value = null
    tell(error.message || '读取计划和执行记录失败。', 'error')
  } finally { loading.value = false }
}

function errorMessageReset() { message.value = ''; messageKind.value = 'info' }
function captureLocation() {
  if (!navigator.geolocation) return tell('此浏览器不支持 GPS 定位。可以手工输入或在地图上选点。', 'error')
  locating.value = true
  navigator.geolocation.getCurrentPosition(position => {
    const coords = position.coords
    const point = [Number(coords.longitude), Number(coords.latitude)]
    location.point = point
    location.rawPoint = [...point]
    location.correctedPoint = []
    location.source = 'GPS'
    location.accuracyM = Number(coords.accuracy)
    location.measuredAt = new Date(position.timestamp).toISOString()
    location.correctionReason = ''
    locating.value = false
    tell('已取得浏览器定位。到达判定会使用原始 GPS 坐标。', 'success')
  }, error => {
    locating.value = false
    tell(error.code === 1 ? '定位权限被拒绝；允许定位，或改用地图选点和手工输入。' : error.code === 3 ? '定位超时；可重试或改用地图选点和手工输入。' : '获取定位失败；可重试或改用地图选点和手工输入。', 'error')
  }, { enableHighAccuracy: true, timeout: 15000, maximumAge: 0 })
}

function useDemoLocation() {
  const point = pointGeometry(selectedSite.value?.geometry)
  if (!execution.value) return tell('请先开始执行，再使用演示定位。', 'error')
  if (!point) return tell('当前计划点没有可用坐标，不能设置演示定位。', 'error')
  location.point = [...point]
  location.rawPoint = [...point]
  location.correctedPoint = []
  location.source = 'TEST'
  location.accuracyM = 5
  location.measuredAt = new Date().toISOString()
  location.correctionReason = ''
  tell('已设置演示模拟坐标（TEST），它来自计划点，不是设备 GPS。', 'success')
}

function setMapPoint(point) {
  location.point = point || []
  location.measuredAt = new Date().toISOString()
  if (location.source === 'GPS') {
    location.correctedPoint = point ? [...point] : []
    location.correctionReason = ''
  } else {
    location.source = 'MAP'
    location.rawPoint = point ? [...point] : []
    location.correctedPoint = []
    location.accuracyM = ''
  }
}

async function startExecution() {
  if (!plan.value || !userId) return tell('缺少发布计划或当前用户 ID，请重新选择身份。', 'error')
  saving.value = true
  try {
    const now = new Date().toISOString().slice(0, 19).replace('T', ' ')
    execution.value = await createRecord('field_execution', {
      task_id: Number(taskId.value), plan_id: Number(plan.value.id), started_by: Number(userId), started_at: now
    })
    positions.value = []; checks.value = []; exceptions.value = []; observations.value = []
    tell('执行批次已写入 field_execution。', 'success')
  } catch (error) { tell(error.message || '开始执行失败。', 'error') }
  finally { saving.value = false }
}

function setManualCoordinate(axis, value) {
  const next = [...location.point]
  while (next.length < 2) next.push('')
  next[axis] = value === '' ? '' : Number(value)
  location.point = next
  if (location.source !== 'GPS') {
    location.source = 'MANUAL'
    location.rawPoint = [...next]
    location.accuracyM = ''
    location.measuredAt = new Date().toISOString()
  } else {
    location.correctedPoint = [...next]
    location.correctionReason = ''
  }
}

async function saveArrivalCheck() {
  if (!execution.value) return tell('请先开始执行。', 'error')
  if (!selectedSite.value || selectedSite.value.site_type !== 'POINT') return tell('请选择一个计划点。', 'error')
  const target = pointGeometry(selectedSite.value.geometry)
  if (!target) return tell('计划点没有有效 Point 几何，不能计算到达距离。', 'error')
  const measured = ['GPS', 'TEST'].includes(location.source) ? location.rawPoint : location.point
  if (!validWgs84(measured?.[0], measured?.[1])) return tell('请先获取 GPS，或输入合法的经纬度。', 'error')
  if (location.source === 'GPS' && location.correctedPoint.length && !location.correctionReason.trim()) return tell('修正 GPS 坐标时请填写修正原因。', 'error')
  saving.value = true
  try {
    const time = location.measuredAt || new Date().toISOString()
    const distance = distanceMeters(measured, target)
    const inside = insideBoundary(measured, taskBoundary.value)
    const isMeasuredLocation = ['GPS', 'TEST'].includes(location.source)
    const accuracyOk = isMeasuredLocation && location.accuracyM !== '' && Number(location.accuracyM) <= Number(selectedSite.value.max_accuracy_m || 30)
    const radius = Number(selectedSite.value.arrival_radius_m || 50)
    const passed = isMeasuredLocation && inside && accuracyOk && distance <= radius && !location.correctedPoint.length
    const reason = location.source === 'TEST'
      ? !inside ? '演示模拟（TEST）：位置超出任务边界。' : !accuracyOk ? '演示模拟（TEST）：模拟精度未达到计划要求。' : distance > radius ? '演示模拟（TEST）：与计划点距离超过到达半径。' : '演示模拟（TEST）：坐标取自计划点，演示核验通过；不是设备 GPS 实测。'
      : location.source !== 'GPS'
      ? '地图选点或手工输入仅作为补位证据，不自动判定到达成功。'
      : location.correctedPoint.length
        ? '坐标经过人工修正，需由负责人审核例外，不能自动判定到达成功。'
        : !inside ? '位置超出任务边界。' : !accuracyOk ? 'GPS 精度未达到计划要求。' : distance > radius ? '与计划点的距离超过到达半径。' : 'GPS 位置在任务范围内，距离和精度均满足要求。'
    const position = await createRecord('position_record', {
      execution_id: Number(execution.value.id), user_id: Number(userId),
      raw_longitude: Number(measured[0]), raw_latitude: Number(measured[1]), measured_at: time.slice(0, 19).replace('T', ' '),
      accuracy_m: location.accuracyM === '' ? null : Number(location.accuracyM),
      source: location.source, coordinate_system: 'WGS84',
      original_payload: { longitude: Number(measured[0]), latitude: Number(measured[1]), source: location.source, measuredAt: time, accuracyM: location.accuracyM === '' ? null : Number(location.accuracyM) },
      corrected_longitude: location.correctedPoint.length ? Number(location.correctedPoint[0]) : null,
      corrected_latitude: location.correctedPoint.length ? Number(location.correctedPoint[1]) : null,
      correction_reason: location.correctedPoint.length ? location.correctionReason.trim() : null
    })
    const check = await createRecord('arrival_check', {
      execution_id: Number(execution.value.id), site_id: Number(selectedSite.value.id), position_id: Number(position.id),
      distance_m: Number(distance.toFixed(2)), inside_scope: inside ? 1 : 0, accuracy_ok: accuracyOk ? 1 : 0,
      result: passed ? 'PASSED' : 'FAILED', reason
    })
    positions.value = [position, ...positions.value]
    checks.value = [check, ...checks.value]
    tell(passed ? (location.source === 'TEST' ? '演示模拟（TEST）核验通过，记录已写入数据库；这不是 GPS 实测。' : 'GPS 定位和核验记录已写入数据库。') : '定位证据已保存，页面计算结果未通过；原因已记录。', passed ? 'success' : 'error')
  } catch (error) { tell(error.message || '保存定位和核验记录失败。', 'error') }
  finally { saving.value = false }
}

function activateObservationForSite() {
  const row = observations.value.find(item => String(item.site_id) === String(selectedSiteId.value))
  activeObservationId.value = row ? String(row.id) : ''
  activeObservationSiteId.value = row ? String(row.site_id) : ''
  if (row) {
    observation.observedAt = row.observed_at ? String(row.observed_at).slice(0, 10) : ''
    observation.speciesName = row.provisional_name || '待鉴定'
    observation.habitat = row.habitat || ''
    observation.quantity = row.quantity ?? ''
    observation.behavior = row.description || ''
  } else {
    Object.assign(observation, { observedAt: '', speciesName: '待鉴定', habitat: '', quantity: '', behavior: '' })
  }
  observationFiles.value = []
}

function chooseObservationFiles(event) {
  observationFiles.value = Array.from(event.target.files || [])
  observationProgress.value = 0
}

async function saveObservationDraft() {
  if (!execution.value || !selectedSite.value) return tell('请先开始执行并选择一个计划点。', 'error')
  if (latestCheckBySite.value.get(String(selectedSite.value.id))?.result !== 'PASSED' && !arrivalExceptionApproved(selectedSite.value.id)) return tell('该点位尚未通过 GPS 到达核验或获得管理者例外批准，不能保存为已完成观察。', 'error')
  if (!observation.habitat.trim()) return tell('请填写观察生境。', 'error')
  saving.value = true
  try {
    const saved = await saveObservationRecord(taskId.value, execution.value.id, selectedSite.value.id, {
      observed_at: observation.observedAt || new Date().toISOString().slice(0, 10),
      provisional_name: observation.speciesName || '待鉴定',
      habitat: observation.habitat.trim(),
      quantity: observation.quantity === '' ? null : Number(observation.quantity),
      description: observation.behavior.trim() || null
    }, activeObservationSiteId.value === String(selectedSite.value.id) ? activeObservationId.value : '')
    activeObservationId.value = String(saved.id)
    activeObservationSiteId.value = String(selectedSite.value.id)
    observations.value = [saved, ...observations.value.filter(item => String(item.id) !== String(saved.id))]
    if (observationFiles.value.length) {
      uploadingObservation.value = true
      observationProgress.value = 0
      const uploaded = await uploadObservationMedia(taskId.value, saved.id, observationFiles.value, value => { observationProgress.value = value })
      const mediaById = new Map([...(saved.media || []), ...uploaded].map(file => [String(file.file_id), file]))
      saved.media = [...mediaById.values()]
      observations.value = [saved, ...observations.value.filter(item => String(item.id) !== String(saved.id))]
      observationFiles.value = []
      if (observationFileInput.value) observationFileInput.value.value = ''
      tell(`观察草稿已保存，${uploaded.length} 个媒体文件已关联到样本。`, 'success')
    } else {
      tell('观察草稿已保存到数据库；可以选择照片或音频后再次保存上传。', 'success')
    }
  } catch (error) { tell(error.message || '保存观察或上传媒体失败。', 'error') }
  finally { saving.value = false; uploadingObservation.value = false }
}

async function submitException() {
  if (!execution.value) return tell('请先开始执行。', 'error')
  if (!exceptionForm.reason.trim()) return tell('请填写现场情况原因。', 'error')
  saving.value = true
  try {
    const item = await createRecord('field_exception', {
      execution_id: Number(execution.value.id), site_id: selectedSite.value ? Number(selectedSite.value.id) : null,
      position_id: positions.value[0]?.id || null, applicant_id: Number(userId), exception_type: exceptionForm.exceptionType,
      reason: exceptionForm.reason.trim(), waive_arrival: exceptionForm.waiveArrival ? 1 : 0, waive_material: exceptionForm.waiveMaterial ? 1 : 0,
      status: 'PENDING'
    })
    exceptions.value = [item, ...exceptions.value]
    exceptionForm.reason = ''
    tell('现场例外已保存为待处理记录。', 'success')
  } catch (error) { tell(error.message || '保存现场例外失败。', 'error') }
  finally { saving.value = false }
}

watch(taskId, load)
watch(selectedSiteId, () => activateObservationForSite())
onMounted(load)
</script>

<template>
  <div class="page-stack field-execution-page">
    <header class="field-heading"><div><span class="eyebrow">现场执行 · {{ context?.taskNo || `任务 ${taskId}` }}</span><h1>定位核验与现场采集</h1><p>计划、定位、到达核验和例外分别写入对应执行表。</p></div><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '读取中…' : '刷新记录' }}</button></header>
    <p v-if="message" class="field-message" :class="`message-${messageKind}`" role="status">{{ message }}</p>
    <section v-if="context" class="field-context surface-card"><div><span class="eyebrow">{{ context.executionMethod === 'DRONE' ? '无人机任务' : '地面走查任务' }} · 计划 V{{ plan?.version_no }}</span><strong>{{ context.taskNo }} · {{ context.workAreaName }}</strong><small>任务 {{ taskId }} · 批次 {{ execution ? `#${execution.id}` : '尚未开始' }}</small></div><button v-if="!execution" class="primary-button" :disabled="saving" @click="startExecution">{{ saving ? '正在创建…' : '开始执行' }}</button><div v-else class="field-next-actions"><span class="run-status">{{ execution.ended_at ? '执行已结束' : '执行中' }}</span><RouterLink v-if="context.executionMethod === 'DRONE'" :to="`/field/tasks/${taskId}/flights`">无人机架次 →</RouterLink><RouterLink :to="`/field/tasks/${taskId}/submission`">提交成果 →</RouterLink></div></section>

    <template v-if="plan">
      <section class="field-map-layout"><AreaTaskMap :work-area-boundary="workBoundary" :scope-boundary="scopeBoundary" :task-boundary="taskBoundary" :sites="planMapSites" :actual-positions="actualPositions" :task-label="context.taskNo" /><section class="surface-card field-location-card"><div class="section-title"><div><span class="eyebrow">步骤 01</span><h2>记录当前位置</h2></div><span class="step-mark">GPS</span></div><p class="field-help">真实 GPS 与演示模拟使用不同来源保存。人工补位不会自动通过到达核验。</p><div class="location-actions"><button class="primary-button gps-button" type="button" :disabled="locating || !execution" @click="captureLocation">{{ locating ? '正在定位…' : '⌖ 获取 / 刷新 GPS' }}</button><button class="secondary-button demo-location-button" type="button" :disabled="!execution || !selectedSite" @click="useDemoLocation">演示定位（模拟）</button></div><p class="demo-note">演示定位直接使用当前计划点坐标，来源保存为 TEST，不能当作设备 GPS 实测。</p>
          <div class="coordinate-fields"><label>经度 longitude<input :value="location.point[0] ?? ''" type="number" step="any" @input="setManualCoordinate(0,$event.target.value)" /></label><label>纬度 latitude<input :value="location.point[1] ?? ''" type="number" step="any" @input="setManualCoordinate(1,$event.target.value)" /></label></div>
          <div class="location-meta"><span>来源：{{ locationSourceLabel }}</span><span>精度：{{ location.accuracyM === '' ? '—' : `${Number(location.accuracyM).toFixed(1)} 米` }}</span><span>时间：{{ location.measuredAt || '—' }}</span></div>
          <label v-if="location.correctedPoint.length" class="correction-reason">人工修正原因<textarea v-model.trim="location.correctionReason" rows="2" placeholder="说明为什么调整设备坐标" /></label>
          <CoordinateMapPicker :model-value="location.point" :plan-sites="planMapSites" :selected-site-id="selectedSiteId" @update:model-value="setMapPoint" @select-site="selectedSiteId = String($event)" />
          <label class="site-picker">核验计划点<select v-model="selectedSiteId"><option v-for="site in sites.filter(item=>item.site_type==='POINT')" :key="site.id" :value="String(site.id)">{{ site.code }} · {{ site.name }}{{ site.must_visit ? '（必到）' : '' }}</option></select></label>
          <div class="distance-summary"><span>到计划点距离</span><strong>{{ selectedDistance == null ? '—' : `${selectedDistance} 米` }}</strong><span>到达半径 {{ selectedSite?.arrival_radius_m || '—' }} 米</span></div>
          <button class="primary-button wide-button" :disabled="saving || !execution || !selectedSite" @click="saveArrivalCheck">{{ saving ? '保存中…' : '保存定位并核验到达' }}</button>
        </section></section>

      <section class="surface-card field-table-card"><div class="section-title"><div><span class="eyebrow">计划点清单</span><h2>到达核验进度</h2></div><span class="run-status">{{ passedMustVisitCount }} / {{ requiredCount }} 个必到点通过或获批例外</span></div><div class="field-table-scroll"><table><thead><tr><th>计划点</th><th>计划坐标</th><th>最近核验</th><th>距离</th><th>核验说明</th></tr></thead><tbody><tr v-for="site in siteProgress.filter(item=>item.site_type==='POINT')" :key="site.id"><td><button class="site-link" @click="selectedSiteId=String(site.id)">{{ site.code }} · {{ site.name }}</button><small>{{ site.must_visit ? '必到' : '非必到' }} · 照片 {{ site.min_photos }} 张</small></td><td>{{ pointGeometry(site.geometry)?.map(value=>Number(value).toFixed(6)).join(', ') || '—' }}</td><td><span class="result-tag" :class="site.latestCheck?.result==='PASSED'?'passed':'failed'">{{ site.latestCheck?.result==='PASSED'?'通过':arrivalExceptionApproved(site.id)?'例外已批准':site.latestCheck?.result==='FAILED'?'未通过':'未核验' }}</span></td><td>{{ site.latestCheck?.distance_m ?? '—' }} 米</td><td>{{ site.latestCheck?.reason || (arrivalExceptionApproved(site.id) ? '负责人已批准到达例外' : '—') }}</td></tr></tbody></table></div></section>

      <section v-if="context.executionMethod !== 'DRONE'" class="field-two-column"><section class="surface-card observation-card"><div class="section-title"><div><span class="eyebrow">现场材料</span><h2>观察记录与附件</h2></div><span class="run-status">{{ observations.length }} 条草稿</span></div><p class="field-help">观察保存到 observation；照片和音频保存为样本，并关联当前观察记录。</p><label>观察日期<input v-model="observation.observedAt" type="date" /></label><label>暂定物种<input v-model.trim="observation.speciesName" placeholder="待鉴定" /></label><label>数量<input v-model.number="observation.quantity" type="number" min="0" /></label><label>生境<textarea v-model.trim="observation.habitat" rows="2" /></label><label>行为说明<textarea v-model.trim="observation.behavior" rows="2" /></label><label>照片或音频<input ref="observationFileInput" type="file" accept="image/*,audio/*" multiple @change="chooseObservationFiles" /></label><small v-if="observationFiles.length" class="selected-files">已选 {{ observationFiles.length }} 个文件：{{ observationFiles.map(file=>file.name).join('、') }}</small><div v-if="uploadingObservation" class="upload-progress"><span :style="{ width: `${observationProgress}%` }" /></div><button class="primary-button" :disabled="saving || !execution || !selectedSite" @click="saveObservationDraft">{{ saving ? uploadingObservation ? `上传中 ${observationProgress}%…` : '保存中…' : activeObservationId ? '保存修改并上传附件' : '保存观察并上传附件' }}</button><article v-for="item in observations" :key="item.id" class="saved-observation"><strong>{{ item.provisional_name || '待鉴定' }} · {{ sites.find(site=>String(site.id)===String(item.site_id))?.code || '计划点' }}</strong><small>{{ item.observed_at }} · {{ item.habitat }} · {{ item.media?.length || 0 }} 个附件</small><div class="media-links"><a v-for="file in item.media || []" :key="file.file_id" :href="file.content_url" target="_blank" rel="noopener">{{ file.original_name }}（{{ file.media_type === 'IMAGE' ? '照片' : '音频' }}）</a></div></article></section>
        <section class="surface-card exception-card"><div class="section-title"><div><span class="eyebrow">现场例外</span><h2>报告情况</h2></div><span class="run-status">{{ exceptions.length }} 条</span></div><label>类型<select v-model="exceptionForm.exceptionType"><option value="ARRIVAL_BLOCKED">无法到达</option><option value="SITE_UNREACHABLE">样点无法进入</option><option value="WEATHER">天气影响</option><option value="MATERIAL_SHORTAGE">材料不足</option><option value="OTHER">其他</option></select></label><label>原因<textarea v-model.trim="exceptionForm.reason" rows="3" placeholder="说明现场原因" /></label><label class="check-option"><input v-model="exceptionForm.waiveArrival" type="checkbox" />申请豁免到达要求</label><label class="check-option"><input v-model="exceptionForm.waiveMaterial" type="checkbox" />申请豁免材料要求</label><button class="secondary-button" :disabled="saving || !execution" @click="submitException">提交例外申请</button><div v-for="item in exceptions" :key="item.id" class="exception-row"><strong>{{ item.exception_type }} · {{ item.status }}</strong><span>{{ item.reason }}</span><small>{{ item.review_note || '等待管理者处理' }}</small></div></section></section>
    </template>
    <section v-else-if="!loading" class="surface-card no-plan"><h2>无法开始现场执行</h2><p>{{ message || '该任务没有已发布的计划。请负责人先保存并发布计划。' }}</p></section>
  </div>
</template>

<style scoped>
.field-heading,.field-context,.section-title{display:flex;align-items:center;justify-content:space-between;gap:15px}.field-heading{align-items:flex-end}.field-heading h1{margin:5px 0}.field-heading p,.field-help{margin:5px 0 0;color:#7e8b81;font-size:11px;line-height:1.65}.secondary-button{padding:9px 12px;border:1px solid #dbe4dc;border-radius:8px;background:#fff;color:#486c52;font-size:10px}.field-message{margin:0;padding:11px 13px;border-radius:9px;background:#eef4ef;color:#597260;font-size:11px}.message-error{background:#fff0ec;color:#a1473c}.message-success{background:#eaf5ec;color:#2f7549}.field-context{padding:15px 18px;border:1px solid #e4eae4;border-radius:13px;background:#fff}.field-context>div{display:grid;gap:4px}.field-context strong{font-size:14px}.field-context small{color:#859188;font-size:10px}.run-status,.step-mark{padding:7px 10px;border-radius:9px;background:#eaf3ec;color:#34754a;font-size:10px}.field-map-layout{display:grid;grid-template-columns:minmax(0,1.08fr) minmax(360px,.92fr);align-items:start;gap:14px}.field-location-card,.field-table-card,.observation-card,.exception-card{padding:18px;border:1px solid #e5eae4;border-radius:14px;background:#fff}.section-title h2{margin:4px 0 0;font-size:16px}.field-help{margin:11px 0}.gps-button{margin:5px 0 12px}.coordinate-fields{display:grid;grid-template-columns:1fr 1fr;gap:10px}.coordinate-fields label,.observation-card>label,.exception-card>label:not(.check-option){display:grid;gap:5px;color:#627267;font-size:10px}.coordinate-fields input,.site-picker select,.observation-card input,.observation-card textarea,.exception-card select,.exception-card textarea{width:100%;padding:9px;border:1px solid #dce4dc;border-radius:8px;background:#fff;color:#314438;font-size:11px}.location-meta{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:5px;margin:9px 0;color:#77857b;font-size:9px}.location-meta span:last-child{grid-column:1/-1}.correction-reason,.site-picker{display:grid;gap:6px;margin:9px 0;color:#627267;font-size:10px}.correction-reason textarea{padding:9px;border:1px solid #dce4dc;border-radius:8px}.site-picker select{margin-top:2px}.distance-summary{display:flex;align-items:center;justify-content:space-between;gap:7px;margin:10px 0;padding:10px;border-radius:8px;background:#f5f8f4;color:#78867c;font-size:9px}.distance-summary strong{color:#2e7044;font-size:13px}.wide-button{width:100%}.field-table-card{display:grid;gap:12px}.field-table-scroll{overflow:auto}.field-table-scroll table{width:100%;min-width:720px;border-collapse:collapse;text-align:left}.field-table-scroll th{padding:9px;background:#f1f5ef;color:#526958;font-size:10px}.field-table-scroll td{padding:10px;border-bottom:1px solid #edf0ec;color:#596b5e;font-size:10px}.field-table-scroll td small{display:block;margin-top:4px;color:#8a968d;font-size:9px}.site-link{padding:0;border:0;background:transparent;color:#2e6942;font-weight:650;cursor:pointer}.result-tag{padding:5px 8px;border-radius:99px;background:#f2f2ef;color:#758179;font-size:9px}.result-tag.passed{background:#e7f3e9;color:#2e7448}.result-tag.failed{background:#fff1ec;color:#a3483d}.field-two-column{display:grid;grid-template-columns:1fr 1fr;gap:14px}.observation-card,.exception-card{display:grid;align-content:start;gap:10px}.observation-card>button,.exception-card>button{justify-self:start}.check-option{display:flex;align-items:center;gap:7px;color:#6e7e72;font-size:10px}.exception-row{display:grid;gap:4px;padding:9px 0;border-top:1px solid #edf0ec}.exception-row strong{font-size:10px}.exception-row span,.exception-row small{color:#7d8a80;font-size:10px}.no-plan{padding:24px}.no-plan h2{font-size:17px}.no-plan p{color:#75847a;font-size:11px}
@media(max-width:900px){.field-map-layout,.field-two-column{grid-template-columns:1fr}}@media(max-width:600px){.field-heading,.field-context,.section-title{align-items:flex-start;flex-direction:column}.coordinate-fields{grid-template-columns:1fr}.distance-summary{align-items:flex-start;flex-direction:column}}
.field-next-actions{display:flex;align-items:center;gap:8px;flex-wrap:wrap}.field-next-actions a{padding:8px 10px;border:1px solid #dce4dc;border-radius:7px;color:#477353;font-size:10px;text-decoration:none}
.location-actions{display:flex;gap:8px;flex-wrap:wrap}.location-actions .gps-button{margin:5px 0 8px}.demo-location-button{margin:5px 0 8px;border-color:#d8b978;color:#8a6426}.demo-note{margin:0 0 9px;color:#9a7434;font-size:9px;line-height:1.5}.observation-card input[type=file]{padding:8px;background:#f9fbf8}.selected-files{color:#63766a;font-size:9px;line-height:1.5}.upload-progress{height:6px;overflow:hidden;border-radius:9px;background:#edf1ec}.upload-progress span{display:block;height:100%;border-radius:9px;background:#4e9a67;transition:width .2s}.saved-observation{display:grid;gap:5px;padding:10px 0;border-top:1px solid #edf0ec}.saved-observation strong{color:#405747;font-size:10px}.saved-observation small{color:#819087;font-size:9px}.media-links{display:flex;gap:7px;flex-wrap:wrap}.media-links a{color:#34754a;font-size:9px}
</style>
