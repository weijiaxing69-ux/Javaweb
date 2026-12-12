<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { listRecords } from '../../api/execution/records.js'
import { activeTaskId, setActiveTaskId } from '../../auth/activeTask.js'

const route = useRoute()
const router = useRouter()
const taskId = ref(String(route.query.taskId || activeTaskId.value || ''))
const loading = ref(false)
const message = ref('')
const error = ref('')
const tables = ref({ plans: [], sites: [], executions: [], positions: [], checks: [], exceptions: [], submissions: [], acceptances: [], flights: [] })

function parseJson(value) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') { try { return JSON.parse(value) } catch { return {} } }
  return {}
}
function statusLabel(value) { return ({ DRAFT: '草稿', PUBLISHED: '已发布', PENDING: '待验收', RETURNED: '需补正', APPROVED: '已通过', PASSED: '通过', FAILED: '未通过', APPROVE: '通过', RETURN: '退回' })[value] || value || '—' }
function csvCell(value) { return `"${String(value ?? '').replaceAll('"', '""').replaceAll('\r', ' ').replaceAll('\n', ' ')}"` }
function exportGeometry(rows, category, version, recordId, name, geometryValue) {
  const geometry = parseJson(geometryValue)
  const addPoint = (point, label) => rows.push([category, taskId.value, version, recordId, label, point[0], point[1], 'WGS84', '已发布计划', '', '', name])
  if (geometry.type === 'Point') addPoint(geometry.coordinates, name)
  if (geometry.type === 'LineString') geometry.coordinates.forEach((point, index) => addPoint(point, `${name} 节点${index + 1}`))
  if (geometry.type === 'Polygon') geometry.coordinates.forEach((ring, ringIndex) => ring.forEach((point, index) => addPoint(point, `${name} 边界${ringIndex + 1}-${index + 1}`)))
  if (geometry.type === 'MultiPolygon') geometry.coordinates.forEach((polygon, polygonIndex) => polygon.forEach((ring, ringIndex) => ring.forEach((point, index) => addPoint(point, `${name} 区域${polygonIndex + 1}-${ringIndex + 1}-${index + 1}`))))
}

const taskOptions = computed(() => [...new Map(tables.value.plans.map(row => {
  const snapshot = parseJson(row.task_snapshot)
  return [String(row.task_id), { id: String(row.task_id), name: snapshot.taskNo || snapshot.task_no || `任务 ${row.task_id}`, method: snapshot.executionMethod || snapshot.execution_method || '' }]
})).values()])
const taskPlans = computed(() => tables.value.plans.filter(row => String(row.task_id) === taskId.value).sort((a, b) => Number(a.version_no) - Number(b.version_no)))
const publishedPlans = computed(() => taskPlans.value.filter(row => row.status === 'PUBLISHED'))
const taskExecutions = computed(() => tables.value.executions.filter(row => String(row.task_id) === taskId.value))
const executionIds = computed(() => new Set(taskExecutions.value.map(row => String(row.id))))
const taskSites = computed(() => tables.value.sites.filter(row => publishedPlans.value.some(plan => String(plan.id) === String(row.plan_id))))
const taskPositions = computed(() => tables.value.positions.filter(row => executionIds.value.has(String(row.execution_id))))
const taskChecks = computed(() => tables.value.checks.filter(row => executionIds.value.has(String(row.execution_id))))
const taskExceptions = computed(() => tables.value.exceptions.filter(row => executionIds.value.has(String(row.execution_id))))
const taskSubmissions = computed(() => tables.value.submissions.filter(row => executionIds.value.has(String(row.execution_id))))
const submissionIds = computed(() => new Set(taskSubmissions.value.map(row => String(row.id))))
const taskAcceptances = computed(() => tables.value.acceptances.filter(row => submissionIds.value.has(String(row.submission_id))))
const taskFlights = computed(() => tables.value.flights.filter(row => executionIds.value.has(String(row.execution_id))))
const pendingExceptions = computed(() => taskExceptions.value.filter(row => row.status === 'PENDING').length)
const pendingSubmissions = computed(() => taskSubmissions.value.filter(row => row.status === 'PENDING').length)
const passedChecks = computed(() => taskChecks.value.filter(row => row.result === 'PASSED').length)
const currentTask = computed(() => taskOptions.value.find(row => row.id === taskId.value))
const latestPublished = computed(() => publishedPlans.value[publishedPlans.value.length - 1] || null)
const areaName = computed(() => parseJson(latestPublished.value?.area_snapshot).workAreaName || '未记录作业区')
const methodLabel = computed(() => currentTask.value?.method === 'DRONE' ? '无人机巡查' : currentTask.value?.method === 'GROUND' ? '地面走查' : '未记录')

async function load() {
  loading.value = true; error.value = ''; message.value = ''
  try {
    const [plans, sites, executions, positions, checks, exceptions, submissions, acceptances, flights] = await Promise.all([
      listRecords('task_plan'), listRecords('plan_site'), listRecords('field_execution'), listRecords('position_record'),
      listRecords('arrival_check'), listRecords('field_exception'), listRecords('task_submission'), listRecords('task_acceptance'), listRecords('flight_record')
    ])
    tables.value = { plans, sites, executions, positions, checks, exceptions, submissions, acceptances, flights }
    if (!taskId.value && plans.length) taskId.value = String(plans[0].task_id)
    if (taskId.value) setActiveTaskId(taskId.value, currentTask.value?.method || '')
  } catch (cause) { error.value = cause.message || '读取执行概览失败。' }
  finally { loading.value = false }
}

function selectTask(value) {
  taskId.value = String(value)
  setActiveTaskId(taskId.value, taskOptions.value.find(task => task.id === taskId.value)?.method || '')
  router.replace({ query: { ...route.query, taskId: taskId.value } })
}

function downloadCsv() {
  const rows = [['类别', '任务ID', '计划版本', '记录ID', '关联ID', '经度 longitude', '纬度 latitude', '坐标系', '来源', '结果/状态', '时间', '说明']]
  for (const plan of taskPlans.value) {
    const snapshot = parseJson(plan.task_snapshot)
    rows.push(['计划', taskId.value, plan.version_no, plan.id, '', '', '', '', '', statusLabel(plan.status), plan.published_at || plan.updated_at, snapshot.taskNo || snapshot.task_no || ''])
    const area = parseJson(plan.area_snapshot)
    exportGeometry(rows, '作业区边界', plan.version_no, plan.id, '完整作业区', area.workAreaBoundary)
    exportGeometry(rows, '执行范围', plan.version_no, plan.id, area.subareaName || area.workAreaName || '任务边界', area.taskBoundary || area.boundary || area.scopeBoundary)
  }
  for (const site of taskSites.value) {
    let geometry = parseJson(site.geometry)
    let coordinates = geometry.coordinates || []
    if (geometry.type === 'Point') rows.push(['计划点', taskId.value, publishedPlans.value.find(row => String(row.id) === String(site.plan_id))?.version_no, site.id, site.plan_id, coordinates[0], coordinates[1], 'WGS84', '已发布计划', site.site_type, '', `${site.code} ${site.name}`])
    else if (geometry.type === 'LineString') coordinates.forEach((point, index) => rows.push(['计划样线', taskId.value, publishedPlans.value.find(row => String(row.id) === String(site.plan_id))?.version_no, site.id, `${site.code} 节点${index + 1}`, point[0], point[1], 'WGS84', '已发布计划', site.site_type, '', site.name]))
  }
  for (const position of taskPositions.value) {
    rows.push(['原始定位', taskId.value, '', position.id, position.execution_id, position.raw_longitude, position.raw_latitude, position.coordinate_system, position.source, '', position.measured_at, '设备/地图原始位置'])
    if (position.corrected_longitude != null && position.corrected_latitude != null) rows.push(['人工修正定位', taskId.value, '', position.id, position.execution_id, position.corrected_longitude, position.corrected_latitude, position.coordinate_system, 'MANUAL_CORRECTION', '', position.measured_at, position.correction_reason])
  }
  for (const check of taskChecks.value) rows.push(['到达核验', taskId.value, '', check.id, check.site_id, '', '', 'WGS84', '', statusLabel(check.result), '', check.reason])
  for (const exception of taskExceptions.value) rows.push(['现场例外', taskId.value, '', exception.id, exception.site_id || exception.execution_id, '', '', '', '', statusLabel(exception.status), exception.reviewed_at || '', `${exception.reason} ${exception.review_note || ''}`])
  for (const submission of taskSubmissions.value) {
    rows.push(['成果提交', taskId.value, '', submission.id, submission.execution_id, '', '', '', '', statusLabel(submission.status), submission.created_at, submission.summary])
    const snapshot = parseJson(submission.result_snapshot)
    for (const observation of snapshot.observations || []) rows.push(['观察样本', taskId.value, snapshot.planVersion || '', submission.id, observation.siteCode || observation.siteId, '', '', '', '', observation.status || '', observation.observedAt || submission.created_at, `${observation.speciesName || '待鉴定'}；数量 ${observation.quantity ?? '—'}；${observation.habitat || ''}；${observation.behavior || ''}`])
  }
  for (const acceptance of taskAcceptances.value) rows.push(['成果验收', taskId.value, '', acceptance.id, acceptance.submission_id, '', '', '', '', statusLabel(acceptance.decision), acceptance.created_at, acceptance.opinion])
  for (const flight of taskFlights.value) rows.push(['无人机架次', taskId.value, '', flight.id, flight.execution_id, '', '', '', '', '', `${flight.started_at} - ${flight.ended_at || ''}`, `${flight.flight_no} ${flight.description} ${flight.exception_note || ''}`])
  const content = '\uFEFF' + rows.map(row => row.map(csvCell).join(',')).join('\r\n')
  const url = URL.createObjectURL(new Blob([content], { type: 'text/csv;charset=utf-8' }))
  const anchor = document.createElement('a')
  anchor.href = url; anchor.download = `task-${taskId.value}-execution-export.csv`; anchor.click(); URL.revokeObjectURL(url)
  message.value = '已从当前页面读取的数据库记录生成 CSV。'
}

onMounted(load)
watch(() => route.query.taskId, value => { if (value && String(value) !== taskId.value) taskId.value = String(value) })
</script>

<template>
  <div class="page-stack overview-page">
    <header class="page-heading"><div><span class="eyebrow">统计与导出 · 执行模块</span><h1>任务执行概览</h1><p>统计来自九张执行表的 CRUD 查询结果；导出在浏览器生成 CSV，坐标包含系别和来源。</p></div><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '读取中…' : '刷新数据' }}</button></header>
    <p v-if="error" class="feedback error">{{ error }}</p><p v-if="message" class="feedback">{{ message }}</p>
    <section class="filter-bar surface-card"><label>选择已有任务<select :value="taskId" @change="selectTask($event.target.value)"><option value="">请选择</option><option v-for="task in taskOptions" :key="task.id" :value="task.id">{{ task.name }} · ID {{ task.id }}</option></select></label><span v-if="currentTask">{{ methodLabel }} · {{ areaName }}</span><button :disabled="!taskId || !taskPlans.length" @click="downloadCsv">导出当前任务 CSV</button><RouterLink v-if="taskId" class="accept-link" :to="`/manager/tasks/${taskId}/acceptance`">打开成果验收 →</RouterLink></section>
    <div v-if="taskId && taskPlans.length" class="metric-grid"><article class="surface-card"><span>计划版本</span><strong>{{ taskPlans.length }}</strong><small>已发布 {{ publishedPlans.length }} 版</small></article><article class="surface-card"><span>执行批次</span><strong>{{ taskExecutions.length }}</strong><small>历史版本按执行批次关联</small></article><article class="surface-card"><span>计划项</span><strong>{{ taskSites.length }}</strong><small>点位与样线</small></article><article class="surface-card"><span>定位 / 到达核验</span><strong>{{ taskPositions.length }} / {{ passedChecks }} / {{ taskChecks.length }}</strong><small>已通过 / 核验总数</small></article><article class="surface-card"><span>成果提交</span><strong>{{ taskSubmissions.length }}</strong><small>待验收 {{ pendingSubmissions }}</small></article><article class="surface-card"><span>例外 / 架次</span><strong>{{ taskExceptions.length }} / {{ taskFlights.length }}</strong><small>待处理例外 {{ pendingExceptions }}</small></article></div>
    <section v-if="taskId && taskPlans.length" class="surface-card data-section"><div class="section-heading"><div><span class="eyebrow">当前任务</span><h2>计划与版本</h2></div></div><article v-for="plan in taskPlans" :key="plan.id" class="data-row"><span><strong>计划 V{{ plan.version_no }} · {{ statusLabel(plan.status) }}</strong><small>计划 ID {{ plan.id }} · 更新时间 {{ plan.updated_at || '—' }}</small></span><RouterLink :to="`/manager/tasks/${taskId}/plan`">查看计划</RouterLink></article></section>
    <section v-else-if="!loading" class="surface-card empty-state"><h2>没有可统计的计划</h2><p>先在负责人工作台输入任务模块提供的已有任务 ID，并保存一份计划草稿。</p><RouterLink to="/manager/ground">前往地面计划</RouterLink></section>
  </div>
</template>

<style scoped>
.page-heading,.section-heading{display:flex;align-items:flex-end;justify-content:space-between;gap:14px}.page-heading h1{margin:4px 0}.page-heading p{margin:5px 0;color:#819087;font-size:11px}.filter-bar,.data-section,.empty-state{padding:16px;border:1px solid #e4eae4;border-radius:13px;background:#fff}.filter-bar{display:flex;align-items:flex-end;gap:12px;flex-wrap:wrap}.filter-bar label{display:grid;gap:5px;color:#65756a;font-size:10px}.filter-bar select{min-width:240px;padding:9px;border:1px solid #dce4dc;border-radius:8px;background:#fff;color:#354b3b}.filter-bar>span{margin-bottom:8px;color:#637368;font-size:10px}.filter-bar button,.filter-bar a,.data-row>a,.empty-state>a{padding:8px 10px;border:1px solid #dce4dc;border-radius:7px;background:#fff;color:#477353;font-size:10px;text-decoration:none}.filter-bar .accept-link{margin-left:auto}.metric-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px}.metric-grid article{display:grid;gap:7px;padding:15px;border:1px solid #e4eae4;border-radius:11px;background:#fff}.metric-grid span,.metric-grid small{color:#819087;font-size:10px}.metric-grid strong{color:#2e6643;font-size:22px}.section-heading{align-items:center}.section-heading h2{margin:4px 0;color:#344b3a;font-size:15px}.data-row{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:11px 0;border-top:1px solid #edf0ec}.data-row>span{display:grid;gap:4px}.data-row strong{color:#425747;font-size:10px}.data-row small{color:#88948c;font-size:9px}.empty-state h2{margin:4px 0;color:#344b3a;font-size:15px}.empty-state p{color:#819087;font-size:10px}.feedback{padding:10px;border-radius:8px;background:#eaf5ec;color:#2f7549;font-size:10px}.feedback.error{background:#fff0ec;color:#a1473c}@media(max-width:750px){.metric-grid{grid-template-columns:repeat(2,minmax(0,1fr))}.filter-bar{align-items:stretch;flex-direction:column}.filter-bar select{width:100%}.filter-bar .accept-link{margin-left:0}}@media(max-width:480px){.metric-grid{grid-template-columns:1fr}}
</style>
