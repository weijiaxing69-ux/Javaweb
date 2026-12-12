<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { setActiveTaskId } from '../../auth/activeTask.js'
import { getPlanContext, getPlanDraft, savePlanDraft, publishPlan, getPlanVersions, getPlanVersion } from '../../api/execution/plan.js'
import { getWorkArea, listWorkAreas } from '../../api/fieldwork/index.js'
import PlanMapEditor from './PlanMapEditor.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const executionMethod = computed(() => taskContext.value?.executionMethod || 'GROUND')
const isDroneTask = computed(() => executionMethod.value === 'DRONE')
const taskContext = ref(null)
const loading = ref(false)
const saving = ref(false)
const publishing = ref(false)
const dirty = ref(false)
const message = ref('')
const messageKind = ref('info')
const planId = ref(null)
const versionNo = ref(null)
const lockVersion = ref(0)
const updatedAt = ref(null)
const publishedPlanId = ref(null)
const sites = ref([])
const publishedVersions = ref([])
const selectedVersion = ref(null)
const historyLoading = ref(false)
const workAreas = ref([])
const selectedWorkAreaId = ref('')
const workAreaLoading = ref(false)
const snapshots = reactive({ area: '{}', requirements: '{}', task: '{}' })
const dronePlan = reactive({ enabled: false, surveyAreaText: '', takeoffPointText: '', landingPointText: '', imageResolution: '', imageOverlap: '', captureMode: '垂直影像' })
let requestSequence = 0

function parseGeometry(text) {
  try { return text ? JSON.parse(text) : null } catch { return null }
}
function parseObject(text, label) {
  try {
    const value = JSON.parse(text)
    if (value && typeof value === 'object' && !Array.isArray(value)) return value
  } catch { /* internal snapshot only */ }
  throw new Error(`${label}暂时无法读取，请重新载入任务。`)
}
const mapSites = computed(() => sites.value.map(site => ({ ...site, geometry: parseGeometry(site.geometryText) })))
const mapSurveyArea = computed(() => parseGeometry(dronePlan.surveyAreaText))
const mapTakeoffPoint = computed(() => parseGeometry(dronePlan.takeoffPointText))
const mapLandingPoint = computed(() => parseGeometry(dronePlan.landingPointText))
const mapTaskBoundary = computed(() => {
  try {
    const area = parseObject(snapshots.area, '任务区域')
    return area.taskBoundary || area.boundary || taskContext.value?.boundary || null
  } catch { return taskContext.value?.boundary || null }
})
const mapScopeBoundary = computed(() => {
  try { return parseObject(snapshots.area, '任务区域').scopeBoundary || taskContext.value?.boundary || null }
  catch { return taskContext.value?.boundary || null }
})
const mapWorkAreaBoundary = computed(() => {
  try { return parseObject(snapshots.area, '任务区域').workAreaBoundary || taskContext.value?.workAreaBoundary || taskContext.value?.boundary || null }
  catch { return taskContext.value?.workAreaBoundary || taskContext.value?.boundary || null }
})
const hasDroneGeometry = computed(() => Boolean(mapSurveyArea.value || mapTakeoffPoint.value || mapLandingPoint.value))
const canEditPlan = computed(() => ['DRAFT', 'PENDING_ACCEPT', 'PENDING_START'].includes(taskContext.value?.taskStatus))
const canStartRevision = computed(() => canEditPlan.value && !planId.value && publishedVersions.value.length > 0)

function tell(text, kind = 'info') { message.value = text; messageKind.value = kind }
function formatShortDate(value) {
  if (!value) return '尚未保存'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '—'
  return new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }).format(date)
}
function geometryLabel(site) {
  const geometry = parseGeometry(site.geometryText)
  if (!geometry) return '请在地图上设置位置'
  if (geometry.type === 'Point') return '样点位置已设置'
  if (geometry.type === 'LineString') return `${isDroneTask.value ? '计划样线' : '走查路线'}已绘制 · ${geometry.coordinates?.length ?? 0} 个节点`
  return '调查位置已设置'
}
function droneGeometryLabel(text, kind) {
  if (!parseGeometry(text)) return `尚未设置${kind}`
  return kind === '巡查区' ? '巡查区边界已绘制' : `${kind}位置已设置`
}
function defaultSiteName(siteType, index) {
  const order = String(index + 1).padStart(2, '0')
  if (siteType === 'LINE') return `${isDroneTask.value ? '计划样线' : '走查路线'} ${order}`
  return `走查点 ${order}`
}
function blankSite(siteType = isDroneTask.value ? 'LINE' : 'POINT') {
  const isLine = siteType === 'LINE'
  return { code: `${isLine ? 'L' : 'P'}${String(sites.value.length + 1).padStart(2, '0')}`, name: defaultSiteName(siteType, sites.value.length), siteType, orderNo: sites.value.length, geometryText: '', mustVisit: !isLine, arrivalRadiusM: isLine ? null : 50, maxAccuracyM: isLine ? null : 30, minPhotos: isDroneTask.value ? 0 : 1, minAudio: 0, instructions: '' }
}

function applyAreaSnapshot(value) {
  const source = value && typeof value === 'object' && !Array.isArray(value) ? value : {}
  const parentBoundary = source.workAreaBoundary || taskContext.value?.workAreaBoundary || taskContext.value?.boundary || source.boundary || null
  const scopeBoundary = source.scopeBoundary || taskContext.value?.boundary || source.boundary || parentBoundary
  const selectedBoundary = source.taskBoundary || source.boundary || scopeBoundary
  snapshots.area = JSON.stringify({
    ...source,
    boundaryVersion: source.boundaryVersion ?? taskContext.value?.boundaryVersion,
    scopeBoundaryVersion: source.scopeBoundaryVersion ?? source.boundaryVersion ?? taskContext.value?.boundaryVersion,
    workAreaBoundaryVersion: source.workAreaBoundaryVersion ?? taskContext.value?.workAreaBoundaryVersion,
    workAreaBoundary: parentBoundary,
    scopeBoundary,
    boundary: selectedBoundary,
    taskBoundary: selectedBoundary
  })
}

function resetTaskState() {
  taskContext.value = null
  planId.value = null
  versionNo.value = null
  lockVersion.value = 0
  updatedAt.value = null
  publishedPlanId.value = null
  sites.value = []
  selectedWorkAreaId.value = ''
  publishedVersions.value = []
  selectedVersion.value = null
  snapshots.area = '{}'
  snapshots.requirements = '{}'
  snapshots.task = '{}'
  Object.assign(dronePlan, { enabled: false, surveyAreaText: '', takeoffPointText: '', landingPointText: '', imageResolution: '', imageOverlap: '', captureMode: '垂直影像' })
  dirty.value = false
}

async function changeWorkArea(workAreaId, savedSnapshot = {}, markDirty = true) {
  if (!workAreaId) return
  workAreaLoading.value = true
  try {
    const area = await getWorkArea(workAreaId)
    const workAreaBoundary = parseGeometry(area.boundaryJson || area.boundary)
    if (!workAreaBoundary) throw new Error('所选作业区没有可读取的边界，请先到作业区管理中完善边界。')
    const taskBoundary = savedSnapshot.taskBoundary || savedSnapshot.boundary || workAreaBoundary
    selectedWorkAreaId.value = String(area.workAreaId || workAreaId)
    taskContext.value = {
      ...taskContext.value,
      workAreaId: area.workAreaId || Number(workAreaId),
      workAreaName: area.name,
      workAreaBoundary,
      workAreaBoundaryVersion: area.boundaryVersion,
      boundaryVersion: savedSnapshot.boundaryVersion || area.boundaryVersion,
      boundary: taskBoundary
    }
    applyAreaSnapshot({
      ...savedSnapshot,
      workAreaId: area.workAreaId || Number(workAreaId),
      workAreaName: area.name,
      workAreaBoundary,
      workAreaBoundaryVersion: area.boundaryVersion,
      boundaryVersion: savedSnapshot.boundaryVersion || area.boundaryVersion,
      scopeBoundary: savedSnapshot.scopeBoundary || workAreaBoundary,
      taskBoundary,
      boundary: taskBoundary
    })
    if (markDirty) dirty.value = true
  } catch (error) {
    tell(error.message || '读取作业区边界失败。', 'error')
  } finally {
    workAreaLoading.value = false
  }
}

function applyRequirements(value) {
  const requirements = value && typeof value === 'object' && !Array.isArray(value) ? { ...value } : {}
  const drone = requirements.drone && typeof requirements.drone === 'object' ? requirements.drone : {}
  delete requirements.drone
  snapshots.requirements = JSON.stringify(requirements)
  Object.assign(dronePlan, {
    enabled: Boolean(drone.enabled),
    surveyAreaText: drone.surveyArea ? JSON.stringify(drone.surveyArea) : '',
    takeoffPointText: drone.takeoffPoint ? JSON.stringify(drone.takeoffPoint) : '',
    landingPointText: drone.landingPoint ? JSON.stringify(drone.landingPoint) : '',
    imageResolution: drone.imageRequirements?.resolution ?? '',
    imageOverlap: drone.imageRequirements?.overlap ?? '',
    captureMode: drone.imageRequirements?.captureMode ?? '垂直影像'
  })
}

function buildRequirements() {
  const requirements = parseObject(snapshots.requirements, '计划要求')
  if (!isDroneTask.value) return requirements
  if (!dronePlan.imageResolution.trim() || !dronePlan.imageOverlap.trim() || !dronePlan.captureMode?.trim()) {
    throw new Error('请填写影像分辨率、影像重叠度和拍摄方式。')
  }
  const drone = {
    enabled: true,
    imageRequirements: {
      resolution: dronePlan.imageResolution.trim(),
      overlap: dronePlan.imageOverlap.trim(),
      captureMode: dronePlan.captureMode
    }
  }
  for (const [key, text, type] of [
    ['surveyArea', dronePlan.surveyAreaText, 'Polygon'],
    ['takeoffPoint', dronePlan.takeoffPointText, 'Point'],
    ['landingPoint', dronePlan.landingPointText, 'Point']
  ]) {
    if (!text) continue
    const geometry = parseGeometry(text)
    if (!geometry || geometry.type !== type) throw new Error(`${key === 'surveyArea' ? '巡查区' : key === 'takeoffPoint' ? '起飞点' : '降落点'}需要在地图上重新设置。`)
    drone[key] = geometry
  }
  return { ...requirements, drone }
}

// 页面进入或 taskId 改变时读取上下文、草稿和已发布版本，恢复页面状态。
async function loadTask(requestedTaskId = taskId.value) {
  const sequence = ++requestSequence
  resetTaskState()
  if (!requestedTaskId) return tell('缺少任务编号，请从负责人工作台选择任务。', 'error')
  loading.value = true
  tell('正在读取任务计划…')
  try {
    const [context, areaPage] = await Promise.all([
      getPlanContext(requestedTaskId, route.meta.executionMethod || route.query.method || 'GROUND'),
      listWorkAreas(1, 100)
    ])
    if (sequence !== requestSequence) return
    taskContext.value = context
    workAreas.value = areaPage.items || []
    setActiveTaskId(context.taskId, context.executionMethod)
    applyAreaSnapshot({
      boundaryVersion: context.boundaryVersion,
      scopeBoundaryVersion: context.boundaryVersion,
      workAreaBoundaryVersion: context.workAreaBoundaryVersion,
      subareaId: context.subareaId,
      subareaBoundaryVersion: context.subareaBoundaryVersion,
      subareaBoundary: context.subareaBoundary,
      boundary: context.boundary,
      scopeBoundary: context.boundary,
      taskBoundary: context.boundary,
      workAreaBoundary: context.workAreaBoundary
    })
    snapshots.task = JSON.stringify({ taskId: context.taskId, taskNo: context.taskNo, executionMethod: context.executionMethod, startsAt: context.startsAt, endsAt: context.endsAt })
    const data = await getPlanDraft(requestedTaskId)
    if (sequence !== requestSequence) return
    planId.value = data.planId
    publishedPlanId.value = data.planId ? null : context.currentPlanId
    versionNo.value = data.versionNo
    lockVersion.value = data.lockVersion ?? 0
    updatedAt.value = data.updatedAt
    const savedArea = data.areaSnapshot?.workAreaId ? data.areaSnapshot : context.areaSnapshot || {}
    if (savedArea.workAreaId) {
      await changeWorkArea(savedArea.workAreaId, savedArea, false)
      if (sequence !== requestSequence) return
    }
    applyRequirements(data.requirements ?? {})
    if (data.taskSnapshot) snapshots.task = JSON.stringify(data.taskSnapshot)
    sites.value = (data.sites ?? []).map(site => ({ ...site, geometryText: site.geometry ? JSON.stringify(site.geometry) : '' }))
    const versions = await getPlanVersions(requestedTaskId)
    if (sequence !== requestSequence) return
    publishedVersions.value = versions
    dirty.value = false
    tell(data.planId ? '草稿已载入。发布历史按当前任务单独显示。' : '尚无计划草稿，可以开始添加调查点位。', 'success')
  } catch (error) {
    if (sequence === requestSequence) tell(error.message || '读取任务计划失败。', 'error')
  } finally {
    if (sequence === requestSequence) loading.value = false
  }
}

// immediate: true 表示组件首次显示时也立即执行一次加载。
watch(taskId, id => loadTask(id), { immediate: true })

function addSite(siteType = isDroneTask.value ? 'LINE' : 'POINT') { sites.value.push(blankSite(siteType)); dirty.value = true }
function removeSite(index) { sites.value.splice(index, 1); sites.value.forEach((site, orderNo) => { site.orderNo = orderNo }); dirty.value = true }
function setSiteType(index, siteType) {
  const site = sites.value[index]
  if (!site || site.siteType === siteType) return
  const oldDefaultName = defaultSiteName(site.siteType, index)
  const oldPrefix = site.siteType === 'LINE' ? 'L' : 'P'
  const nextPrefix = siteType === 'LINE' ? 'L' : 'P'
  if (new RegExp(`^${oldPrefix}\\d+$`).test(site.code)) site.code = `${nextPrefix}${String(index + 1).padStart(2, '0')}`
  if (!site.name?.trim() || site.name === oldDefaultName) site.name = defaultSiteName(siteType, index)
  site.siteType = siteType
  site.geometryText = ''
  if (siteType === 'LINE') {
    site.mustVisit = false
    site.arrivalRadiusM = null
    site.maxAccuracyM = null
  } else {
    site.mustVisit = true
    site.arrivalRadiusM ??= 50
    site.maxAccuracyM ??= 30
  }
  dirty.value = true
}
function applySiteGeometry({ index, siteType, geometry }) {
  const site = sites.value[index]
  if (!site) return
  site.siteType = siteType
  site.geometryText = JSON.stringify(geometry)
  if (siteType === 'LINE') site.mustVisit = false
  dirty.value = true
}
function applyDroneGeometry({ target, geometry }) {
  const key = target === 'surveyArea' ? 'surveyAreaText' : target === 'takeoffPoint' ? 'takeoffPointText' : 'landingPointText'
  dronePlan[key] = JSON.stringify(geometry)
  dronePlan.enabled = true
  dirty.value = true
}
function applyTaskBoundary(geometry) {
  const area = parseObject(snapshots.area, '任务区域')
  applyAreaSnapshot({ ...area, boundary: geometry, taskBoundary: geometry })
  dirty.value = true
}
async function openVersion(id) {
  const requestedTaskId = taskId.value
  try {
    selectedVersion.value = await getPlanVersion(requestedTaskId, id)
    if (requestedTaskId !== taskId.value) selectedVersion.value = null
  } catch (error) { tell(error.message || '读取计划版本失败。', 'error') }
}

async function beginRevision(id) {
  if (!canStartRevision.value) return
  if (dirty.value && !window.confirm('开始新修订会放弃当前未保存的修改，是否继续？')) return
  try {
    const version = await getPlanVersion(taskId.value, id)
    planId.value = null
    versionNo.value = null
    lockVersion.value = 0
    updatedAt.value = null
    publishedPlanId.value = null
    if (version.areaSnapshot) applyAreaSnapshot({
      ...version.areaSnapshot,
      boundaryVersion: taskContext.value?.boundaryVersion,
      scopeBoundaryVersion: taskContext.value?.boundaryVersion,
      workAreaBoundaryVersion: taskContext.value?.workAreaBoundaryVersion,
      workAreaBoundary: taskContext.value?.workAreaBoundary,
      scopeBoundary: taskContext.value?.boundary,
      subareaId: taskContext.value?.subareaId,
      subareaBoundaryVersion: taskContext.value?.subareaBoundaryVersion,
      subareaBoundary: taskContext.value?.subareaBoundary
    })
    applyRequirements(version.requirements ?? {})
    if (version.taskSnapshot) snapshots.task = JSON.stringify(version.taskSnapshot)
    sites.value = (version.sites ?? []).map(site => ({ ...site, geometryText: site.geometry ? JSON.stringify(site.geometry) : '' }))
    selectedVersion.value = null
    dirty.value = true
    tell(`已载入第 ${version.versionNo} 版内容。保存后会创建新的计划版本。`, 'success')
  } catch (error) { tell(error.message || '读取历史计划失败。', 'error') }
}

// 保存按钮调用此函数：整理表单数据，检查点/线几何，再提交草稿。
async function save() {
  if (saving.value || loading.value || !taskId.value) return
  saving.value = true
  try {
    // payload 是本次 PUT 请求正文；字段对应计划快照和计划点/线。
    const payload = {
      lockVersion: lockVersion.value,
      areaSnapshot: parseObject(snapshots.area, '任务区域'),
      requirements: buildRequirements(),
      taskSnapshot: parseObject(snapshots.task, '任务信息'),
      // map 把页面中的每个计划项转换成后端接收的统一结构。
      sites: sites.value.map((site, index) => {
        const siteType = isDroneTask.value ? 'LINE' : (site.siteType || 'POINT')
        const order = String(index + 1).padStart(2, '0')
        const code = String(site.code || '').trim() || `${siteType === 'LINE' ? 'L' : 'P'}${order}`
        const name = String(site.name || '').trim() || defaultSiteName(siteType, index)
        if (code !== site.code || name !== site.name) {
          site.code = code
          site.name = name
          dirty.value = true
        }
        const geometry = parseGeometry(site.geometryText)
        if (!geometry) throw new Error(`请先在地图上设置“${site.name || `计划点 ${index + 1}`}”的位置。`)
        const expectedGeometryType = siteType === 'LINE' ? 'LineString' : 'Point'
        if (geometry.type !== expectedGeometryType) throw new Error(`${siteType === 'LINE' ? (isDroneTask.value ? '计划样线' : '走查路线') : '走查点'}几何类型不正确，请在地图上重新绘制。`)
        return {
          code: site.code.trim(), name: site.name.trim(), siteType, orderNo: index,
          geometry, mustVisit: siteType === 'LINE' ? false : Boolean(site.mustVisit),
          arrivalRadiusM: siteType === 'POINT' ? Number(site.arrivalRadiusM) : null,
          maxAccuracyM: siteType === 'POINT' ? Number(site.maxAccuracyM) : null,
          minPhotos: Number(site.minPhotos || 0), minAudio: Number(site.minAudio || 0), instructions: site.instructions || null
        }
      })
    }
    if (!payload.areaSnapshot.workAreaId || !payload.areaSnapshot.workAreaBoundary) {
      throw new Error('请先选择一个有有效边界的作业区，再保存计划。')
    }
    // 等待后端保存成功，再用响应中的版本号和计划项刷新页面。
    const data = await savePlanDraft(taskId.value, payload)
    planId.value = data.planId
    versionNo.value = data.versionNo
    lockVersion.value = data.lockVersion
    updatedAt.value = data.updatedAt
    sites.value = (data.sites ?? []).map(site => ({ ...site, geometryText: site.geometry ? JSON.stringify(site.geometry) : '' }))
    dirty.value = false
    tell(`第 ${versionNo.value} 版草稿已保存。`, 'success')
  } catch (error) { tell(error.message || '保存计划失败。', 'error') }
  finally { saving.value = false }
}

// 刷新当前任务的已发布版本列表。
async function refreshVersions() {
  const requestedTaskId = taskId.value
  historyLoading.value = true
  try {
    const versions = await getPlanVersions(requestedTaskId)
    if (requestedTaskId === taskId.value) publishedVersions.value = versions
  } catch (error) { tell(error.message || '读取版本历史失败。', 'error') }
  finally { historyLoading.value = false }
}

// 发布按钮调用此函数；发布前要求草稿已保存且没有未保存修改。
async function publish() {
  if (publishing.value || saving.value || loading.value || !taskId.value) return
  if (!planId.value) return tell('请先保存草稿，再发布计划。', 'error')
  if (dirty.value) return tell('计划有未保存的修改，请先保存后再发布。', 'error')
  if (!selectedWorkAreaId.value) return tell('计划没有关联作业区，不能发布。', 'error')
  if (!isDroneTask.value && !sites.value.some(site => site.siteType === 'POINT')) return tell('地面计划至少需要一个走查点。', 'error')
  if (isDroneTask.value && (!mapSurveyArea.value || !mapTakeoffPoint.value || !mapLandingPoint.value || !sites.value.some(site => site.siteType === 'LINE'))) {
    return tell('无人机计划需要巡查区、起降点和至少一条样线。', 'error')
  }
  if (!window.confirm(`确认发布“${taskContext.value?.taskNo || `任务 ${taskId.value}`}”的第 ${versionNo.value} 版计划吗？发布后本版本只读。`)) return
  publishing.value = true
  try {
    const version = await publishPlan(taskId.value, lockVersion.value)
    publishedPlanId.value = version.planId
    planId.value = null
    versionNo.value = null
    lockVersion.value = 0
    updatedAt.value = null
    selectedVersion.value = version
    taskContext.value = await getPlanContext(taskId.value)
    await refreshVersions()
    tell(`第 ${version.versionNo} 版计划已发布并绑定到当前任务。`, 'success')
  } catch (error) { tell(error.message || '发布计划失败。', 'error') }
  finally { publishing.value = false }
}
</script>

<template>
  <div class="plan-page">
    <div class="page-heading">
      <div><RouterLink class="back-link" :to="isDroneTask ? '/manager/drone' : '/manager/ground'">← 返回{{ isDroneTask ? '无人机巡查' : '地面调查' }}列表</RouterLink><p class="eyebrow">{{ isDroneTask ? '无人机巡查计划' : '地面调查计划' }}</p><h1>{{ taskContext?.taskNo || `任务 ${taskId}` }}</h1><p class="subtitle"><span v-if="taskContext?.workAreaName" class="plan-location">{{ taskContext.projectName }} <i>›</i> {{ taskContext.workAreaName }} <i>›</i> {{ taskContext.subareaId ? `${taskContext.subareaCode} ${taskContext.subareaName}` : '全作业区' }}</span><span>任务边界必须落在所选空间内，发布后按版本锁定。</span></p></div>
      <div class="heading-actions"><button v-if="canStartRevision" type="button" class="secondary" @click="beginRevision(publishedVersions[0].planId)">基于当前版本创建修订</button><button type="button" class="secondary" :disabled="loading || saving" @click="loadTask()">重新载入</button></div>
    </div>
    <p v-if="message" class="status-message" :class="`is-${messageKind}`" role="status">{{ message }}</p>
    <p v-if="taskContext && !canEditPlan" class="status-message">任务已开始或已完成，历史计划版本已锁定。</p>

    <section class="plan-area-card">
      <div><span class="eyebrow">计划所属作业区</span><strong>{{ taskContext?.workAreaName || '先选择一个作业区' }}</strong><small>任务 ID {{ taskId }} 由任务管理模块提供；此页只保存计划草稿和计划点。</small></div>
      <label>选择作业区<select v-model="selectedWorkAreaId" :disabled="workAreaLoading || loading || !canEditPlan" @change="changeWorkArea($event.target.value)"><option value="">请选择本单位有效作业区</option><option v-for="area in workAreas" :key="area.workAreaId" :value="String(area.workAreaId)">{{ area.name }} · 边界 v{{ area.boundaryVersion }}</option></select></label>
    </section>

    <section class="summary-card">
      <div><span>计划状态</span><strong>{{ publishedPlanId ? '已发布' : planId ? '草稿编辑中' : '待创建' }}</strong></div>
      <div><span>当前草稿版本</span><strong>{{ versionNo ? `第 ${versionNo} 版` : '首次保存时建立' }}</strong></div>
      <div><span>{{ isDroneTask ? '计划样线' : '走查点' }}</span><strong>{{ sites.length }} 个</strong></div>
      <div><span>最近保存</span><strong>{{ formatShortDate(updatedAt) }}</strong></div>
    </section>

    <section class="editor-section">
      <div class="section-heading"><div><h2>{{ isDroneTask ? '计划样线' : '地面走查点与路线' }}</h2><p>{{ isDroneTask ? '无人机模块只维护飞行样线和影像巡查要求，不混入地面到点采集。' : '必到走查点用于GPS到达核验；走查路线用于记录现场行进路径。' }}地图坐标与表单使用WGS84。</p></div><div class="section-actions"><button v-if="!isDroneTask" type="button" class="secondary" :disabled="!canEditPlan" @click="addSite('POINT')">＋ 添加走查点</button><button v-if="!isDroneTask" type="button" class="secondary" :disabled="!canEditPlan" @click="addSite('LINE')">＋ 添加走查路线</button><button v-if="isDroneTask" type="button" class="secondary" :disabled="!canEditPlan" @click="addSite('LINE')">＋ 添加计划样线</button></div></div>
      <div class="plan-workspace">
        <div class="plan-map-column">
          <PlanMapEditor v-if="taskContext?.boundary" :boundary="mapScopeBoundary" :work-area-boundary="mapWorkAreaBoundary" :task-boundary="mapTaskBoundary" :editable="canEditPlan" :execution-method="executionMethod" :sites="mapSites" :survey-area="isDroneTask ? mapSurveyArea : null" :takeoff-point="isDroneTask ? mapTakeoffPoint : null" :landing-point="isDroneTask ? mapLandingPoint : null" @site-geometry="applySiteGeometry" @drone-geometry="applyDroneGeometry" @task-boundary-geometry="applyTaskBoundary" @create-site="addSite" />
        </div>
        <div class="plan-sites-column">
          <div v-if="!sites.length" class="empty-state"><strong>还没有{{ isDroneTask ? '计划样线' : '走查点' }}</strong><span>{{ isDroneTask ? '至少绘制一条计划样线后才能发布无人机任务。' : '地面任务至少需要一个走查点。' }}添加计划项后，在左侧地图点击并设置位置。</span></div>
          <article v-for="(site, index) in sites" :key="`${site.code}-${index}`" class="site-card">
            <div class="site-heading"><div><span class="site-number">{{ String(index + 1).padStart(2, '0') }}</span><div><h3>{{ site.name || `${site.siteType === 'LINE' ? (isDroneTask ? '计划样线' : '走查路线') : '调查点位'} ${index + 1}` }}</h3><small>{{ site.code || `未填写编号` }} · {{ site.siteType === 'LINE' ? (isDroneTask ? '无人机样线' : '走查路线') : '地面必到点位' }}</small></div></div><button type="button" class="text-button" :disabled="!canEditPlan" @click="removeSite(index)">删除</button></div>
            <div class="site-fields">
              <label v-if="!isDroneTask">调查类型<select :value="site.siteType" @change="setSiteType(index, $event.target.value)"><option value="POINT">走查点</option><option value="LINE">走查路线</option></select></label>
              <label>{{ isDroneTask ? '样线编号' : site.siteType === 'LINE' ? '路线编号' : '走查点编号' }}<input v-model.trim="site.code" maxlength="40" :placeholder="isDroneTask || site.siteType === 'LINE' ? '例如 L01' : '例如 P01'" /></label>
              <label>{{ isDroneTask ? '样线名称' : site.siteType === 'LINE' ? '路线名称' : '走查点名称' }}<input v-model.trim="site.name" maxlength="120" :placeholder="isDroneTask || site.siteType === 'LINE' ? '例如 北坡林缘走查路线' : '例如 北坡林缘样点'" /></label>
              <label v-if="!isDroneTask && site.siteType === 'POINT'">到达判定半径<input v-model.number="site.arrivalRadiusM" type="number" min="30" max="300" /><small>米</small></label>
              <label v-if="!isDroneTask && site.siteType === 'POINT'">定位误差上限<input v-model.number="site.maxAccuracyM" type="number" min="0.1" step="0.1" /><small>米</small></label>
              <label v-if="!isDroneTask">最低照片数<input v-model.number="site.minPhotos" type="number" min="0" max="20" /></label>
              <label v-if="!isDroneTask">最低音频数<input v-model.number="site.minAudio" type="number" min="0" max="20" /></label>
              <label v-if="!isDroneTask && site.siteType === 'POINT'" class="check-label"><input v-model="site.mustVisit" type="checkbox" /> 执行必到</label>
              <label class="wide-field">{{ isDroneTask ? '样线执行说明' : site.siteType === 'LINE' ? '路线执行说明' : '现场调查说明' }}<input v-model.trim="site.instructions" maxlength="1000" placeholder="说明调查重点或现场注意事项" /></label>
              <div class="location-status" :class="{ 'location-ready': parseGeometry(site.geometryText) }"><span class="location-dot" />{{ geometryLabel(site) }}</div>
            </div>
          </article>
          <section v-if="isDroneTask" class="drone-section drone-inline-section">
            <div class="section-heading"><div><h2>巡查区域与影像要求</h2><p>在左侧地图设置普查多边形和起降点；计划样线需绘制在任务范围内。</p></div><span class="module-tag">无人机任务</span></div>
            <div class="drone-status-list"><span :class="{ ready: mapSurveyArea }">{{ droneGeometryLabel(dronePlan.surveyAreaText, '巡查区') }}</span><span :class="{ ready: mapTakeoffPoint }">{{ droneGeometryLabel(dronePlan.takeoffPointText, '起飞点') }}</span><span :class="{ ready: mapLandingPoint }">{{ droneGeometryLabel(dronePlan.landingPointText, '降落点') }}</span></div>
            <div class="drone-grid">
              <label>影像分辨率<input v-model.trim="dronePlan.imageResolution" placeholder="例如 20 MP" /></label>
              <label>影像重叠度<input v-model.trim="dronePlan.imageOverlap" placeholder="例如 80%" /></label>
              <label>拍摄方式<select v-model="dronePlan.captureMode"><option>垂直影像</option><option>倾斜摄影</option><option>视频巡查</option><option>其他</option></select></label>
            </div>
          </section>
        </div>
      </div>
    </section>

    <section class="history-section">
      <div class="section-heading"><div><h2>已发布计划版本</h2><p>版本按任务分别管理。这里只显示当前任务的历史记录。</p></div><button type="button" class="secondary" :disabled="historyLoading" @click="refreshVersions">{{ historyLoading ? '刷新中…' : '刷新版本' }}</button></div>
      <div v-if="publishedVersions.length" class="version-list">
        <article v-for="version in publishedVersions" :key="version.planId" class="version-row"><div class="version-stamp">V{{ version.versionNo }}</div><div class="version-copy"><strong>第 {{ version.versionNo }} 版计划</strong><small>{{ formatShortDate(version.publishedAt) }} · {{ version.sites?.length ?? 0 }} 个点位</small></div><button type="button" class="secondary" @click="openVersion(version.planId)">查看内容</button><button v-if="canStartRevision" type="button" class="secondary" @click="beginRevision(version.planId)">基于此版修订</button></article>
      </div>
      <p v-else class="history-message">当前任务还没有已发布版本。</p>
      <article v-if="selectedVersion" class="version-detail"><div class="version-detail-head"><div><span class="eyebrow">历史计划快照</span><h3>第 {{ selectedVersion.versionNo }} 版</h3></div><button type="button" class="text-button" @click="selectedVersion = null">收起</button></div><div class="version-detail-stats"><span>{{ selectedVersion.sites?.length ?? 0 }} 个调查点位</span><span>{{ selectedVersion.requirements?.drone?.enabled ? '无人机巡查计划' : '地面调查计划' }}</span><span>{{ formatShortDate(selectedVersion.publishedAt) }} 发布</span></div><ul v-if="selectedVersion.sites?.length" class="version-site-list"><li v-for="site in selectedVersion.sites" :key="site.siteId || site.code"><strong>{{ site.code }} · {{ site.name }}</strong><span>{{ site.siteType === 'LINE' ? '样线' : '样点' }}{{ site.mustVisit ? ' · 必到' : '' }}</span></li></ul></article>
    </section>

    <div class="save-bar"><span>{{ dirty ? '有尚未保存的修改' : `当前任务 · ${taskContext?.taskNo || taskId}` }}<small>{{ dirty ? '保存后才可以发布计划' : '草稿与发布版本只作用于当前任务' }}</small></span><button type="button" class="secondary" :disabled="!canEditPlan || loading || saving || publishing || !planId || dirty || publishedPlanId" @click="publish">{{ publishing ? '校验并发布中…' : publishedPlanId ? '当前版本已发布' : '校验并发布' }}</button><button type="button" class="primary-button" :disabled="!canEditPlan || loading || saving || publishing || publishedPlanId" @click="save">{{ saving ? '保存中…' : '保存草稿' }}</button></div>
  </div>
</template>

<style scoped>
.plan-page{display:grid;gap:18px}.page-heading,.section-heading,.site-heading,.save-bar{display:flex;align-items:center;justify-content:space-between;gap:16px}.page-heading{align-items:flex-end}.page-heading h1{margin:3px 0}.back-link{display:inline-block;margin-bottom:13px;color:#4e7c5d;font-size:11px;text-decoration:none}.subtitle,.section-heading p{margin:5px 0 0;color:#829087;font-size:12px}.heading-actions{display:flex;gap:8px}.summary-card{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;padding:16px 18px;border:1px solid #e5eae4;border-radius:13px;background:#fff}.summary-card div{display:grid;gap:3px}.summary-card span{color:#859188;font-size:10px}.summary-card strong{font-size:13px}.editor-section,.drone-section,.history-section{padding:21px;border:1px solid #e5eae4;border-radius:15px;background:#fff}.section-heading{align-items:flex-start}.section-heading h2{margin:0;font-size:17px}.secondary{padding:8px 12px;border:1px solid #d7e3d8;border-radius:8px;background:#eef5ef;color:#286344;font-size:11px;font-weight:600}.secondary:hover{background:#e2eee4}.site-card{margin-top:14px;padding:17px;border:1px solid #e7ece7;border-radius:12px;background:#fcfdfb}.site-heading>div{display:flex;align-items:center;gap:9px}.site-heading h3{margin:0;font-size:14px}.site-number{display:grid;place-items:center;width:28px;height:28px;border-radius:8px;background:#eaf3ed;color:#3a7850;font-size:10px;font-weight:700}.text-button{padding:6px 8px;background:transparent;color:#a14a40;font-size:11px}.site-fields{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px;margin-top:14px}.site-fields label,.drone-grid label{display:grid;gap:6px;color:#64736a;font-size:11px;font-weight:600}.site-fields input,.site-fields select,.drone-grid input,.drone-grid select{width:100%;min-width:0;padding:9px 10px;border:1px solid #dce4dc;border-radius:8px;background:#fff;color:#293c30;outline:none;font-size:12px}.site-fields label small{margin-top:-21px;justify-self:end;padding-right:10px;color:#a0aaa3;font-size:9px}.wide-field{grid-column:1/-1}.check-label{display:flex!important;align-items:center;gap:8px!important}.check-label input{width:auto}.location-status{grid-column:1/-1;display:flex;align-items:center;gap:8px;padding:10px 12px;border:1px dashed #e7c798;border-radius:8px;background:#fff9ef;color:#9a6b28;font-size:11px}.location-ready{border-color:#cde0d0;background:#f2f8f3;color:#36704a}.location-dot{width:7px;height:7px;border-radius:50%;background:#d39b4e}.location-ready .location-dot{background:#4b9863}.empty-state{display:grid;gap:4px;margin-top:16px;padding:17px;border:1px dashed #dce5dc;border-radius:11px;background:#fafcf9;color:#324b3b}.empty-state strong{font-size:12px}.empty-state span{color:#859188;font-size:11px}.toggle-row{display:flex;align-items:center;gap:9px;color:#718077;font-size:11px;cursor:pointer}.toggle-row input{position:absolute;width:1px;height:1px;opacity:0}.toggle-track{position:relative;width:34px;height:19px;border-radius:20px;background:#d7ded8;transition:background .2s}.toggle-track:after{position:absolute;top:3px;left:3px;width:13px;height:13px;border-radius:50%;background:#fff;content:"";transition:transform .2s}.toggle-row input:checked+.toggle-track{background:#398257}.toggle-row input:checked+.toggle-track:after{transform:translateX(15px)}.drone-status-list{display:flex;flex-wrap:wrap;gap:8px;margin-top:16px}.drone-status-list span{padding:6px 9px;border-radius:50px;background:#fff4e1;color:#976a26;font-size:10px}.drone-status-list span.ready{background:#eaf4eb;color:#33724a}.drone-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px;margin-top:16px}.drone-disabled-note{margin-top:16px;padding:12px;border-radius:9px;background:#f6f8f5;color:#89958c;font-size:11px}.history-section{display:grid;gap:14px}.version-list{display:grid}.version-row{display:flex;align-items:center;gap:12px;padding:11px 0;border-top:1px solid #edf0ec}.version-stamp{display:grid;place-items:center;width:37px;height:37px;border-radius:11px;background:#e9f2eb;color:#39714b;font-size:11px;font-weight:700}.version-copy{display:grid;flex:1;gap:3px}.version-copy strong{font-size:12px}.version-copy small{color:#89948d;font-size:10px}.history-message{margin:0;padding:14px;border-radius:9px;background:#f7f9f6;color:#89958d;font-size:11px}.version-detail{padding:15px;border:1px solid #e6ece5;border-radius:11px;background:#f9fbf8}.version-detail-head{display:flex;justify-content:space-between;align-items:center}.version-detail-head h3{margin:4px 0 0;font-size:14px}.version-detail-stats{display:flex;flex-wrap:wrap;gap:9px;margin:10px 0}.version-detail-stats span{padding:5px 8px;border-radius:7px;background:#fff;color:#6d7b71;font-size:10px}.version-site-list{display:grid;gap:0;margin:8px 0 0;padding:0;list-style:none}.version-site-list li{display:flex;justify-content:space-between;gap:10px;padding:8px 0;border-top:1px solid #e8ede7;font-size:10px}.version-site-list span{color:#859188}.status-message{margin:0;padding:11px 13px;border-radius:9px;background:#edf3ee;color:#597060;font-size:11px}.status-message.is-error{background:#fff0ed;color:#a14a40}.status-message.is-success{background:#eaf5ec;color:#2e7549}.save-bar{position:sticky;bottom:12px;z-index:3;margin-top:4px;padding:12px 14px;border:1px solid #e1e8e1;border-radius:13px;background:#ffffffed;box-shadow:0 8px 28px #183f2b14;backdrop-filter:blur(12px)}.save-bar>span{display:grid;flex:1;color:#2d4535;font-size:11px;font-weight:700}.save-bar small{margin-top:3px;color:#87928a;font-size:9px;font-weight:400}.save-bar button{white-space:nowrap}@media(max-width:760px){.page-heading,.save-bar{align-items:stretch;flex-direction:column}.heading-actions{width:100%}.summary-card{grid-template-columns:repeat(2,minmax(0,1fr))}.site-fields,.drone-grid{grid-template-columns:1fr 1fr}.wide-field,.location-status{grid-column:1/-1}.save-bar button{width:100%}.section-heading{flex-direction:column}.version-row{flex-wrap:wrap}.version-row .secondary{margin-left:49px}}@media(max-width:460px){.site-fields,.drone-grid{grid-template-columns:1fr}.page-heading{align-items:flex-start}.site-fields .wide-field,.site-fields .location-status{grid-column:auto}.location-status{grid-column:1/-1!important}}
.module-tag{align-self:flex-start;padding:7px 10px;border-radius:8px;background:#eaf3ed;color:#34724a;font-size:10px;font-weight:700}
.section-actions{display:flex;flex-wrap:wrap;justify-content:flex-end;gap:8px}
.subtitle{display:grid;gap:6px}.plan-location{color:#3d6848;font-size:11px;font-weight:700}.plan-location i{padding:0 4px;color:#9aa79d;font-style:normal}
.plan-workspace{display:grid;grid-template-columns:minmax(360px,1fr) minmax(390px,1.08fr);align-items:start;gap:15px;margin-top:16px}.plan-map-column{position:sticky;top:12px;min-width:0}.plan-sites-column{display:grid;gap:10px;min-width:0}.plan-sites-column .site-card{margin:0;padding:14px;background:#fff}.plan-sites-column .site-heading h3{font-size:12px}.plan-sites-column .site-heading small{display:block;margin-top:4px;color:#859188;font-size:9px}.plan-sites-column .site-fields{grid-template-columns:repeat(2,minmax(0,1fr));gap:9px;margin-top:12px}.plan-sites-column .site-fields label{font-size:10px}.plan-sites-column .site-fields input,.plan-sites-column .site-fields select{padding:8px;font-size:11px}.plan-sites-column .empty-state{margin:0}.plan-map-column :deep(.map-card){margin:0;padding:13px}.plan-map-column :deep(.map-heading h3){font-size:14px}.plan-map-column :deep(.map-heading p),.plan-map-column :deep(.tool-hint),.plan-map-column :deep(.map-notice){font-size:10px;line-height:1.5}.plan-map-column :deep(.map-toolbar){gap:6px;margin:9px 0}.plan-map-column :deep(.map-toolbar button){padding:7px 8px;font-size:10px}.plan-map-column :deep(.map-canvas){height:clamp(360px,48vh,520px);min-height:340px}.plan-map-column :deep(.map-legend){gap:8px;font-size:9px}.plan-map-column :deep(.map-legend span){gap:4px}.plan-map-column :deep(.site-select){font-size:10px}.plan-map-column :deep(.site-select select){max-width:190px;padding:6px;font-size:10px}
@media(max-width:1050px){.plan-workspace{grid-template-columns:1fr}.plan-map-column{position:static}.plan-map-column :deep(.map-canvas){height:430px}}
@media(max-width:620px){.plan-workspace{gap:12px}.plan-map-column :deep(.map-canvas){height:350px;min-height:280px}.plan-sites-column .site-fields{grid-template-columns:1fr}.plan-sites-column .site-fields .wide-field,.plan-sites-column .site-fields .location-status{grid-column:auto}}
</style>

<style scoped>
.drone-inline-section{padding:14px;border-color:#e4ebe2;background:#fafcf9}.drone-inline-section .section-heading{align-items:flex-start;gap:8px}.drone-inline-section .section-heading h2{font-size:14px}.drone-inline-section .section-heading p{font-size:10px;line-height:1.5}.drone-inline-section .drone-status-list{margin-top:12px}.drone-inline-section .drone-grid{grid-template-columns:1fr 1fr}.drone-inline-section .drone-grid label:last-child{grid-column:1/-1}@media(max-width:620px){.drone-inline-section .drone-grid{grid-template-columns:1fr}.drone-inline-section .drone-grid label:last-child{grid-column:auto}}
</style>

<style scoped>
.plan-area-card{display:flex;justify-content:space-between;align-items:center;gap:18px;padding:16px 19px;border:1px solid #e2e9e1;border-radius:13px;background:#fff}
.plan-area-card>div{display:grid;gap:4px}.plan-area-card>div>strong{font-size:14px}.plan-area-card>div>small{color:#87938a;font-size:10px}
.plan-area-card>label{display:grid;gap:6px;min-width:min(360px,45%);color:#67766b;font-size:10px}
.plan-area-card select{padding:9px 10px;border:1px solid #dce4dc;border-radius:8px;background:#fff;color:#334a39;font-size:11px}
@media(max-width:650px){.plan-area-card{align-items:stretch;flex-direction:column}.plan-area-card>label{min-width:0}}
</style>
