<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { onLoad, onReady } from '@dcloudio/uni-app'
import { getPlanContext, getPlanDraft, savePlanDraft, publishPlan, getPlanVersions, getPlanVersion } from '../../../../services/execution/plan.js'

const taskId = ref('')
const loading = ref(false)
const saving = ref(false)
const publishing = ref(false)
const dirty = ref(false)
const publishedPlanId = ref(null)
const message = ref('')
const lockVersion = ref(0)
const planId = ref(null)
const versionNo = ref(null)
const snapshots = ref({ area: '{}', requirements: '{}', task: '{}' })
const sites = ref([])
const publishedVersions = ref([])
const selectedVersion = ref(null)
const taskContext = ref(null)
const selectedSiteIndex = ref(0)
const drawingMode = ref('')
const drawingPoints = ref([])
const mapReady = ref(false)
const mapRect = ref(null)
let mapContext = null
const dronePlan = ref({ enabled: false, surveyAreaText: '', takeoffPointText: '', landingPointText: '', imageRequirementsText: '{}' })

const mapBounds = computed(() => {
  const boundary = taskContext.value?.boundary
  const rings = boundary?.type === 'Polygon' ? boundary.coordinates?.slice(0, 1)
    : boundary?.type === 'MultiPolygon' ? (boundary.coordinates ?? []).map(polygon => polygon?.[0]).filter(Boolean) : []
  const points = rings.flat().filter(point => Array.isArray(point) && point.length >= 2)
  if (!points.length) return { minLon: 116.29, maxLon: 116.32, minLat: 39.99, maxLat: 40.02 }
  const lons = points.map(point => Number(point[0]))
  const lats = points.map(point => Number(point[1]))
  const lonSpan = Math.max(0.0001, Math.max(...lons) - Math.min(...lons))
  const latSpan = Math.max(0.0001, Math.max(...lats) - Math.min(...lats))
  return { minLon: Math.min(...lons) - lonSpan * 0.08, maxLon: Math.max(...lons) + lonSpan * 0.08,
    minLat: Math.min(...lats) - latSpan * 0.08, maxLat: Math.max(...lats) + latSpan * 0.08 }
})

function emptySite(siteType = 'POINT') {
  const isLine = siteType === 'LINE'
  return {
    code: '', name: '', siteType,
    geometryText: '',
    mustVisit: !isLine, arrivalRadiusM: isLine ? '' : '50', maxAccuracyM: isLine ? '' : '30',
    minPhotos: '1', minAudio: '0', instructions: ''
  }
}

function notify(text, type = 'none') {
  message.value = text
  if (type !== 'none') uni.showToast({ title: text, icon: type, duration: 2200 })
}

function parseGeometry(text) {
  try { return text ? JSON.parse(text) : null } catch { return null }
}

function geometryLines(geometry) {
  if (!geometry) return []
  if (geometry.type === 'Polygon') return geometry.coordinates?.slice(0, 1) ?? []
  if (geometry.type === 'MultiPolygon') return (geometry.coordinates ?? []).map(polygon => polygon?.[0]).filter(Boolean)
  if (geometry.type === 'LineString') return [geometry.coordinates ?? []]
  return []
}

function projectCoordinate(point) {
  const rect = mapRect.value
  if (!rect) return [0, 0]
  const b = mapBounds.value
  const pad = 22
  return [pad + ((Number(point[0]) - b.minLon) / (b.maxLon - b.minLon)) * (rect.width - pad * 2),
    rect.height - pad - ((Number(point[1]) - b.minLat) / (b.maxLat - b.minLat)) * (rect.height - pad * 2)]
}

function drawMap() {
  if (!mapReady.value || !mapContext || !mapRect.value) return
  const ctx = mapContext
  const { width, height } = mapRect.value
  ctx.clearRect(0, 0, width, height)
  ctx.setFillStyle('#f8fbf8'); ctx.fillRect(0, 0, width, height)
  ctx.setStrokeStyle('#e7eee8'); ctx.setLineWidth(1)
  for (let x = 20; x < width; x += 36) { ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, height); ctx.stroke() }
  for (let y = 20; y < height; y += 36) { ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(width, y); ctx.stroke() }

  const drawPath = (points, color, fill, lineWidth, closed = false) => {
    if (!points || points.length < (closed ? 3 : 2)) return
    ctx.beginPath()
    points.forEach((point, index) => { const [x, y] = projectCoordinate(point); index ? ctx.lineTo(x, y) : ctx.moveTo(x, y) })
    if (closed) ctx.closePath()
    if (fill) { ctx.setFillStyle(fill); ctx.fill() }
    ctx.setStrokeStyle(color); ctx.setLineWidth(lineWidth); ctx.stroke()
  }
  const boundary = taskContext.value?.boundary
  geometryLines(boundary).forEach(line => drawPath(line, '#3b7750', 'rgba(72,126,82,0.10)', 3, true))
  geometryLines(parseGeometry(dronePlan.value.surveyAreaText)).forEach(line => drawPath(line, '#2b7843', 'rgba(67,165,91,0.23)', 2, true))
  const drawPoint = (point, label, color) => {
    if (!Array.isArray(point)) return
    const [x, y] = projectCoordinate(point)
    ctx.beginPath(); ctx.arc(x, y, 6, 0, Math.PI * 2)
    ctx.setFillStyle(color); ctx.fill(); ctx.setStrokeStyle('#fff'); ctx.setLineWidth(2); ctx.stroke()
    if (label) { ctx.setFillStyle('#20352a'); ctx.setFontSize(12); ctx.fillText(label, x + 8, y - 8) }
  }
  sites.value.forEach((site, index) => {
    const geometry = parseGeometry(site.geometryText)
    if (geometry?.type === 'Point') drawPoint(geometry.coordinates, site.code || `P${index + 1}`, '#315dbe')
    if (geometry?.type === 'LineString') drawPath(geometry.coordinates, '#315dbe', null, 3)
  })
  const takeoff = parseGeometry(dronePlan.value.takeoffPointText)
  const landing = parseGeometry(dronePlan.value.landingPointText)
  if (takeoff?.type === 'Point') drawPoint(takeoff.coordinates, '起飞', '#257a47')
  if (landing?.type === 'Point') drawPoint(landing.coordinates, '降落', '#a34335')
  if (drawingPoints.value.length) {
    drawPath(drawingPoints.value, '#d68c16', null, 3)
    drawingPoints.value.forEach(point => drawPoint(point, '', '#e29b23'))
  }
  ctx.draw()
}

function measureMap() {
  if (!taskContext.value?.boundary) return
  uni.createSelectorQuery().select('#planMap').boundingClientRect(rect => {
    if (!rect) return
    mapRect.value = rect; mapReady.value = true
    nextTick(drawMap)
  }).exec()
}

function beginDrawing(mode) {
  if ((mode === 'sitePoint' || mode === 'siteLine') && !sites.value.length) return notify('请先添加计划点')
  if (mode === 'sitePoint' && sites.value[selectedSiteIndex.value]?.siteType === 'LINE') return notify('请先把当前计划项切换为样点')
  if (mode === 'siteLine' && sites.value[selectedSiteIndex.value]?.siteType !== 'LINE') return notify('请先把当前计划项切换为样线')
  drawingMode.value = mode; drawingPoints.value = []; drawMap()
}

function beginLineDrawing() {
  if (drawingPoints.value.length) return notify('请先完成或取消当前绘制，再开始路线')
  let index = selectedSiteIndex.value
  if (sites.value[index]?.siteType !== 'LINE') {
    index = sites.value.findIndex(site => site.siteType === 'LINE')
    if (index < 0) {
      addSite('LINE')
      index = sites.value.length - 1
    }
    selectedSiteIndex.value = index
  }
  beginDrawing('siteLine')
}

function onMapTap(event) {
  if (!drawingMode.value || !mapRect.value) return
  const touch = event.changedTouches?.[0] || event.touches?.[0] || {}
  const hasPagePosition = touch.clientX != null || touch.pageX != null
  const px = touch.clientX ?? touch.pageX ?? touch.x ?? event.detail?.x
  const py = touch.clientY ?? touch.pageY ?? touch.y ?? event.detail?.y
  const x = Number(px) - (hasPagePosition ? mapRect.value.left : 0)
  const y = Number(py) - (hasPagePosition ? mapRect.value.top : 0)
  const pad = 22; const b = mapBounds.value
  const coordinate = [Number((b.minLon + ((x - pad) / (mapRect.value.width - pad * 2)) * (b.maxLon - b.minLon)).toFixed(7)),
    Number((b.minLat + ((mapRect.value.height - pad - y) / (mapRect.value.height - pad * 2)) * (b.maxLat - b.minLat)).toFixed(7))]
  if (drawingMode.value === 'sitePoint') {
    const site = sites.value[selectedSiteIndex.value]
    if (site) { site.siteType = 'POINT'; site.geometryText = JSON.stringify({ type: 'Point', coordinates: coordinate }, null, 2); dirty.value = true }
    drawingMode.value = ''
  } else if (drawingMode.value === 'takeoff' || drawingMode.value === 'landing') {
    dronePlan.value[drawingMode.value === 'takeoff' ? 'takeoffPointText' : 'landingPointText'] = JSON.stringify({ type: 'Point', coordinates: coordinate }, null, 2)
    dronePlan.value.enabled = true; dirty.value = true; drawingMode.value = ''
  } else drawingPoints.value.push(coordinate)
  drawMap()
}

function finishDrawing() {
  if (drawingMode.value === 'siteLine') {
    if (drawingPoints.value.length < 2) return notify('样线至少需要两个节点')
    const site = sites.value[selectedSiteIndex.value]
    if (site) { site.geometryText = JSON.stringify({ type: 'LineString', coordinates: drawingPoints.value }, null, 2); dirty.value = true }
  } else if (drawingMode.value === 'surveyArea') {
    if (drawingPoints.value.length < 3) return notify('巡查区至少需要三个边界点')
    const ring = [...drawingPoints.value, drawingPoints.value[0]]
    dronePlan.value.surveyAreaText = JSON.stringify({ type: 'Polygon', coordinates: [ring] }, null, 2)
    dronePlan.value.enabled = true; dirty.value = true
  }
  drawingMode.value = ''; drawingPoints.value = []; drawMap()
}

function loadDemoPlan() {
  if (taskId.value !== '9001' || !taskContext.value) return
  sites.value = [{ code: 'P01', name: '林缘调查样点', siteType: 'POINT', orderNo: 0,
    geometryText: JSON.stringify({ type: 'Point', coordinates: [116.317, 40.005] }, null, 2),
    mustVisit: true, arrivalRadiusM: '120', maxAccuracyM: '50', minPhotos: '2', minAudio: '0', instructions: '记录林缘植物和动物活动痕迹。' }]
  selectedSiteIndex.value = 0
  dronePlan.value = { enabled: true,
    surveyAreaText: JSON.stringify({ type: 'Polygon', coordinates: [[[116.315, 40.003], [116.319, 40.003], [116.319, 40.007], [116.315, 40.007], [116.315, 40.003]]] }, null, 2),
    takeoffPointText: JSON.stringify({ type: 'Point', coordinates: [116.314, 40.001] }, null, 2),
    landingPointText: JSON.stringify({ type: 'Point', coordinates: [116.320, 40.001] }, null, 2),
    imageRequirementsText: JSON.stringify({ resolution: '20MP', overlap: '80%', captureMode: '垂直影像' }, null, 2) }
  snapshots.value.area = JSON.stringify({ boundaryVersion: taskContext.value.boundaryVersion, boundary: taskContext.value.boundary }, null, 2)
  snapshots.value.task = JSON.stringify({ taskId: taskContext.value.taskId, taskNo: taskContext.value.taskNo,
    executionMethod: taskContext.value.executionMethod, startsAt: taskContext.value.startsAt, endsAt: taskContext.value.endsAt }, null, 2)
  dirty.value = true; notify('演示计划已填好；保存后发布', 'success'); drawMap()
}

async function loadTaskContext() {
  try {
    taskContext.value = await getPlanContext(taskId.value)
    if (!planId.value) {
      snapshots.value.area = JSON.stringify({ boundaryVersion: taskContext.value.boundaryVersion, boundary: taskContext.value.boundary }, null, 2)
      snapshots.value.task = JSON.stringify({ taskId: taskContext.value.taskId, taskNo: taskContext.value.taskNo,
        executionMethod: taskContext.value.executionMethod, startsAt: taskContext.value.startsAt, endsAt: taskContext.value.endsAt }, null, 2)
    }
  } catch (error) { notify(error.message || '读取任务区域失败') }
}

function objectFrom(text, label) {
  let value
  try { value = JSON.parse(text) } catch { throw new Error(`${label}不是有效 JSON`) }
  if (!value || Array.isArray(value) || typeof value !== 'object') throw new Error(`${label}必须是 JSON 对象`)
  return value
}

function applyRequirements(value) {
  const requirements = value && typeof value === 'object' && !Array.isArray(value) ? { ...value } : {}
  const drone = requirements.drone && typeof requirements.drone === 'object' && !Array.isArray(requirements.drone)
    ? requirements.drone : {}
  delete requirements.drone
  snapshots.value.requirements = JSON.stringify(requirements, null, 2)
  dronePlan.value = {
    enabled: Boolean(drone.enabled),
    surveyAreaText: drone.surveyArea ? JSON.stringify(drone.surveyArea, null, 2) : '',
    takeoffPointText: drone.takeoffPoint ? JSON.stringify(drone.takeoffPoint, null, 2) : '',
    landingPointText: drone.landingPoint ? JSON.stringify(drone.landingPoint, null, 2) : '',
    imageRequirementsText: JSON.stringify(drone.imageRequirements ?? {}, null, 2)
  }
}

function buildRequirements() {
  const requirements = objectFrom(snapshots.value.requirements, '其他采集要求')
  const drone = {
    enabled: Boolean(dronePlan.value.enabled),
    imageRequirements: objectFrom(dronePlan.value.imageRequirementsText, '无人机影像要求')
  }
  for (const [key, text] of [
    ['surveyArea', dronePlan.value.surveyAreaText],
    ['takeoffPoint', dronePlan.value.takeoffPointText],
    ['landingPoint', dronePlan.value.landingPointText]
  ]) {
    if (!text.trim()) continue
    let geometry
    try { geometry = JSON.parse(text) } catch { throw new Error(`${key}几何 JSON 无效`) }
    if (!geometry || Array.isArray(geometry) || typeof geometry !== 'object') throw new Error(`${key}必须是 GeoJSON 对象`)
    const expectedType = key === 'surveyArea' ? 'Polygon' : 'Point'
    if (geometry.type !== expectedType) throw new Error(`${key}必须使用 GeoJSON ${expectedType}`)
    drone[key] = geometry
  }
  return { ...requirements, drone }
}

function changeDroneEnabled(event) { dronePlan.value.enabled = Boolean(event.detail.value) }

async function loadDraft() {
  if (!taskId.value) return notify('请从任务列表传入任务编号')
  loading.value = true
  try {
    const data = await getPlanDraft(taskId.value)
    planId.value = data.planId
    versionNo.value = data.versionNo
    lockVersion.value = data.lockVersion ?? 0
    snapshots.value = {
      area: JSON.stringify(data.areaSnapshot?.boundary ? data.areaSnapshot : {
        boundaryVersion: taskContext.value?.boundaryVersion ?? 1,
        boundary: taskContext.value?.boundary ?? {}
      }, null, 2),
      requirements: '{}',
      task: JSON.stringify(data.taskSnapshot ?? {}, null, 2)
    }
    applyRequirements(data.requirements ?? {})
    sites.value = (data.sites ?? []).map(site => ({
      ...site,
      geometryText: JSON.stringify(site.geometry),
      arrivalRadiusM: site.arrivalRadiusM == null ? '' : String(site.arrivalRadiusM),
      maxAccuracyM: site.maxAccuracyM == null ? '' : String(site.maxAccuracyM),
      minPhotos: String(site.minPhotos),
      minAudio: String(site.minAudio)
    }))
    dirty.value = false
    publishedPlanId.value = null
    selectedVersion.value = null
    await loadVersions()
    notify(data.planId ? '草稿已载入' : '暂无草稿，可以创建并保存')
    await nextTick(); drawMap()
  } catch (error) {
    notify(error.message || '读取草稿失败')
  } finally {
    loading.value = false
  }
}

async function loadVersions() {
  try {
    publishedVersions.value = await getPlanVersions(taskId.value)
  } catch (error) {
    publishedVersions.value = []
    notify(error.message || '发布历史暂不可用')
  }
}

async function openVersion(planVersionId) {
  try {
    selectedVersion.value = await getPlanVersion(taskId.value, planVersionId)
  } catch (error) {
    notify(error.message || '读取计划版本失败')
  }
}

function addSite(siteType = 'POINT') { sites.value.push(emptySite(siteType)); selectedSiteIndex.value = sites.value.length - 1; dirty.value = true; drawMap() }
function removeSite(index) {
  sites.value.splice(index, 1)
  sites.value.forEach((site, orderNo) => { site.orderNo = orderNo })
  selectedSiteIndex.value = Math.max(0, Math.min(selectedSiteIndex.value, sites.value.length - 1))
  dirty.value = true; drawMap()
}
function changeSiteType(site, event) {
  const nextType = ['POINT', 'LINE'][Number(event.detail.value)] || 'POINT'
  if (site.siteType === nextType) return
  site.geometryText = ''
  site.siteType = nextType
  site.mustVisit = nextType === 'POINT'
  if (nextType === 'POINT') { site.arrivalRadiusM ||= '50'; site.maxAccuracyM ||= '30' }
  else { site.arrivalRadiusM = ''; site.maxAccuracyM = '' }
  dirty.value = true; drawMap()
}
function changeMustVisit(site, event) { site.mustVisit = Boolean(event.detail.value) }

async function save() {
  if (saving.value || loading.value || !taskId.value) return
  saving.value = true
  try {
    const payload = {
      lockVersion: lockVersion.value,
      areaSnapshot: objectFrom(snapshots.value.area, '区域快照'),
      requirements: buildRequirements(),
      taskSnapshot: objectFrom(snapshots.value.task, '任务快照'),
      sites: sites.value.map((site, index) => {
        let geometry
        try { geometry = JSON.parse(site.geometryText) } catch { throw new Error(`第 ${index + 1} 个计划点的几何 JSON 无效`) }
        return {
          code: site.code,
          name: site.name,
          siteType: site.siteType,
          orderNo: index,
          geometry,
          mustVisit: site.siteType === 'LINE' ? false : Boolean(site.mustVisit),
          arrivalRadiusM: site.siteType === 'POINT' ? Number(site.arrivalRadiusM) : null,
          maxAccuracyM: site.siteType === 'POINT' ? Number(site.maxAccuracyM) : null,
          minPhotos: Number(site.minPhotos),
          minAudio: Number(site.minAudio),
          instructions: site.instructions || null
        }
      })
    }
    const data = await savePlanDraft(taskId.value, payload)
    planId.value = data.planId
    versionNo.value = data.versionNo
    lockVersion.value = data.lockVersion
    sites.value = (data.sites ?? []).map(site => ({
      ...site,
      geometryText: JSON.stringify(site.geometry),
      arrivalRadiusM: site.arrivalRadiusM == null ? '' : String(site.arrivalRadiusM),
      maxAccuracyM: site.maxAccuracyM == null ? '' : String(site.maxAccuracyM),
      minPhotos: String(site.minPhotos),
      minAudio: String(site.minAudio)
    }))
    dirty.value = false
    notify(`第 ${versionNo.value} 版草稿已保存`, 'success')
    drawMap()
  } catch (error) {
    notify(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

function publish() {
  if (publishing.value || saving.value || loading.value || !taskId.value) return
  if (!planId.value) return notify('请先保存草稿，再发布计划')
  if (dirty.value) return notify('计划有未保存的修改，请先保存再发布')
  uni.showModal({
    title: '发布计划',
    content: '发布后本版本将只读，并绑定到任务。确认发布当前草稿吗？',
    success: async result => {
      if (!result.confirm) return
      publishing.value = true
      try {
        const version = await publishPlan(taskId.value, lockVersion.value)
        publishedPlanId.value = version.planId
        selectedVersion.value = version
        await loadVersions()
        notify(`第 ${version.versionNo} 版计划已发布`, 'success')
      } catch (error) {
        notify(error.message || '发布计划失败')
      } finally {
        publishing.value = false
      }
    }
  })
}

function openField() {
  uni.navigateTo({ url: `/pages/modules/execution/tasks/field?taskId=${encodeURIComponent(taskId.value)}` })
}

function openFlights() {
  uni.navigateTo({ url: `/pages/modules/execution/tasks/flights?taskId=${encodeURIComponent(taskId.value)}` })
}

watch([taskContext, sites, dronePlan, drawingPoints], () => nextTick(drawMap), { deep: true })
watch(taskContext, () => nextTick(measureMap), { deep: true })

onReady(() => {
  mapContext = uni.createCanvasContext('planMap')
  nextTick(measureMap)
})

onLoad(async options => {
  taskId.value = String(options?.taskId || '')
  if (taskId.value) await loadTaskContext()
  await loadDraft()
})
</script>

<template>
  <view class="page" @input="dirty = true" @change="dirty = true">
    <view class="title">任务计划草稿</view>
    <view class="meta">任务 {{ taskId || '未提供' }}　·　版本 {{ versionNo ?? '未创建' }}　·　并发锁 {{ lockVersion }}</view>
    <view class="entry-actions">
      <button v-if="taskId === '9001'" class="small-button" @tap="loadDemoPlan">填入演示计划</button>
      <button class="small-button" @tap="openField">现场执行</button>
      <button class="small-button" @tap="openFlights">无人机架次</button>
    </view>
    <view v-if="message" class="notice">{{ message }}</view>
    <view class="section-head">
      <view class="section-title">计划点与样线</view>
      <view class="section-actions"><button v-if="taskContext?.executionMethod !== 'DRONE'" class="small-button" @tap="addSite('POINT')">添加走查点</button><button class="small-button" @tap="addSite('LINE')">{{ taskContext?.executionMethod === 'DRONE' ? '添加计划样线' : '添加走查路线' }}</button></view>
    </view>
    <view v-if="taskContext?.boundary" class="map-card">
      <view class="map-title">作业区计划示意图</view>
      <view class="map-hint">浅绿为任务范围；WGS84 坐标映射到本地示意图，不加载在线底图。先选择绘制工具，再点选地图。</view>
      <view v-if="sites.length" class="site-picker">
        <picker :range="sites" range-key="name" @change="selectedSiteIndex = Number($event.detail.value)">
          <view class="picker">当前计划项：{{ sites[selectedSiteIndex]?.code || sites[selectedSiteIndex]?.name || '请选择' }}　点击切换</view>
        </picker>
      </view>
      <view class="map-tools">
        <button v-if="taskContext?.executionMethod !== 'DRONE'" class="small-button" @tap="beginDrawing('sitePoint')">设置走查点</button>
        <button class="small-button" @tap="beginLineDrawing">{{ taskContext?.executionMethod === 'DRONE' ? '绘制计划样线' : '绘制走查路线' }}</button>
        <button v-if="taskContext?.executionMethod === 'DRONE'" class="small-button" @tap="beginDrawing('surveyArea')">绘制无人机巡查区</button>
        <button v-if="taskContext?.executionMethod === 'DRONE'" class="small-button" @tap="beginDrawing('takeoff')">设置起飞点</button>
        <button v-if="taskContext?.executionMethod === 'DRONE'" class="small-button" @tap="beginDrawing('landing')">设置降落点</button>
        <button v-if="drawingMode === 'siteLine' || drawingMode === 'surveyArea'" class="small-button finish" @tap="finishDrawing">完成绘制</button>
      </view>
      <view class="map-hint">{{ drawingMode ? '绘制中：点击地图；样线至少 2 点，巡查区至少 3 点后完成。' : '当前不在绘制状态。' }}</view>
      <canvas id="planMap" canvas-id="planMap" class="map-canvas" :width="Math.ceil(mapRect?.width || 300)" :height="Math.ceil(mapRect?.height || 210)" @tap="onMapTap" />
      <view class="map-legend">绿线：任务边界　蓝色：计划点/样线　深绿：无人机巡查区　圆点：起降点</view>
    </view>
    <view v-for="(site, index) in sites" :key="index" class="site-card">
      <view class="site-title">{{ site.siteType === 'LINE' ? (taskContext?.executionMethod === 'DRONE' ? '计划样线' : '走查路线') : '走查点' }} {{ index + 1 }} <text class="remove" @tap="removeSite(index)">删除</text></view>
      <input v-model="site.code" class="input" placeholder="编号，如 P01" maxlength="40" />
      <input v-model="site.name" class="input" placeholder="名称" maxlength="120" />
      <picker v-if="taskContext?.executionMethod !== 'DRONE'" :range="['POINT', 'LINE']" @change="changeSiteType(site, $event)">
        <view class="picker">类型：{{ site.siteType === 'POINT' ? '样点' : '样线' }}　点击切换</view>
      </picker>
      <label v-if="site.siteType === 'POINT'" class="check"><switch :checked="site.mustVisit" color="#225d3e" @change="changeMustVisit(site, $event)" />必到样点</label>
      <view class="two-fields" v-if="site.siteType === 'POINT'">
        <input v-model="site.arrivalRadiusM" class="input" type="digit" placeholder="到达半径（30—300 米）" />
        <input v-model="site.maxAccuracyM" class="input" type="digit" placeholder="定位误差上限（米）" />
      </view>
      <view class="two-fields">
        <input v-model="site.minPhotos" class="input" type="number" placeholder="最低照片数 0—20" />
        <input v-model="site.minAudio" class="input" type="number" placeholder="最低音频数" />
      </view>
      <textarea v-model="site.geometryText" class="textarea" auto-height placeholder="GeoJSON；WGS84 经度在前、纬度在后" />
      <input v-model="site.instructions" class="input" placeholder="现场说明（可选）" />
    </view>
    <view v-if="sites.length === 0" class="empty">暂时没有计划点，可以先保存空草稿。</view>
    <view class="section-title drone-title">无人机巡查计划</view>
    <view class="hint">计划保存在 requirements.drone，包含巡查区、起降点和影像要求；发布时服务端会按可信任务边界校验。</view>
    <label class="check"><switch :checked="dronePlan.enabled" color="#225d3e" @change="changeDroneEnabled" />启用无人机巡查</label>
    <textarea v-model="dronePlan.surveyAreaText" class="textarea" auto-height placeholder="巡查区 GeoJSON Polygon" />
    <textarea v-model="dronePlan.takeoffPointText" class="textarea" auto-height placeholder="起飞点 GeoJSON Point，WGS84 经度在前" />
    <textarea v-model="dronePlan.landingPointText" class="textarea" auto-height placeholder="降落点 GeoJSON Point，WGS84 经度在前" />
    <textarea v-model="dronePlan.imageRequirementsText" class="textarea" auto-height placeholder="影像要求 JSON 对象 {}" />
    <view class="section-title snapshots-title">计划快照 JSON</view>
    <textarea v-model="snapshots.area" class="textarea" auto-height placeholder="区域快照 {}" />
    <textarea v-model="snapshots.requirements" class="textarea" auto-height placeholder="其他采集要求 {}" />
    <textarea v-model="snapshots.task" class="textarea" auto-height placeholder="任务快照 {}" />
    <view class="hint">发布时服务端重新核对任务与区域信息；真实任务身份、分派和状态由组长接入的任务接口校验。</view>
    <view class="section-title snapshots-title">已发布版本</view>
    <view v-if="publishedVersions.length === 0" class="hint">暂无已发布版本，或历史接口尚未接入。</view>
    <view v-for="version in publishedVersions" :key="version.planId" class="version-row">
      <text>第 {{ version.versionNo }} 版 · 发布人 {{ version.publishedBy }} · {{ version.publishedAt }}</text>
      <button class="small-button" @tap="openVersion(version.planId)">查看快照</button>
    </view>
    <textarea v-if="selectedVersion" class="textarea" auto-height :value="JSON.stringify(selectedVersion, null, 2)" disabled />
    <button class="action" :disabled="loading || saving" @tap="loadDraft">重新载入</button>
    <button class="action primary" :disabled="loading || saving || publishedPlanId" @tap="save">{{ saving ? '保存中…' : '保存草稿' }}</button>
    <button class="action" :disabled="loading || saving || publishing || !planId || dirty || publishedPlanId" @tap="publish">{{ publishing ? '发布中…' : publishedPlanId ? '已发布' : '发布计划' }}</button>
  </view>
</template>

<style scoped>
.page{padding:18px 16px 36px;color:#24362d}.title{font-size:24px;font-weight:700}.meta{margin:6px 0 14px;color:#607267;font-size:13px;word-break:break-all}.notice,.hint,.empty{padding:11px 12px;margin:10px 0;background:#edf3ee;border-radius:7px;color:#4b6653;font-size:13px}.section-head{display:flex;align-items:center;justify-content:space-between;margin:22px 0 10px}.section-title{font-size:17px;font-weight:700}.small-button{margin:0;padding:4px 14px;font-size:13px;background:#e5efe6;color:#225d3e}.site-card{margin:10px 0;padding:13px;background:#fff;border:1px solid #dce6dd;border-radius:9px}.site-title{display:flex;justify-content:space-between;font-weight:700;margin-bottom:8px}.remove{font-size:13px;color:#a44037;font-weight:400}.input,.picker,.textarea{box-sizing:border-box;width:100%;min-height:42px;margin:6px 0;padding:10px;border:1px solid #cedbd0;border-radius:6px;background:#fff;font-size:14px}.picker{color:#45624c}.check{display:flex;align-items:center;gap:8px;padding:5px 0}.two-fields{display:grid;grid-template-columns:1fr 1fr;gap:8px}.textarea{min-height:76px;font-family:monospace;line-height:1.5}.snapshots-title,.drone-title{margin:22px 0 8px}.action{margin:10px 0 0;background:#edf2ee;color:#225d3e}.primary{background:#225d3e;color:white}.hint{background:#fff5df;color:#785c21}.entry-actions,.map-tools{display:flex;flex-wrap:wrap;gap:8px;margin:10px 0}.map-card{margin:15px 0;padding:13px;background:#fff;border:1px solid #dce6dd;border-radius:9px}.map-title{font-size:16px;font-weight:700}.map-hint,.map-legend{margin:7px 0;color:#617166;font-size:12px;line-height:1.5}.map-canvas{display:block;width:100%;height:420rpx;border:1px solid #d3e0d5;border-radius:7px;touch-action:none}.finish{background:#225d3e;color:white}
.section-actions{display:flex;gap:8px;flex-wrap:wrap}
.version-row{display:flex;align-items:center;justify-content:space-between;gap:10px;padding:10px 0;border-top:1px solid #e1e9e2;font-size:12px}.version-row text{overflow-wrap:anywhere;word-break:break-all}
</style>
