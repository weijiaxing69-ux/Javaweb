<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { loadAmap } from '../../integrations/amap.js'

const props = defineProps({
  boundary: { type: Object, default: null },
  workAreaBoundary: { type: Object, default: null },
  taskBoundary: { type: Object, default: null },
  editable: { type: Boolean, default: true },
  executionMethod: { type: String, default: 'GROUND' },
  sites: { type: Array, default: () => [] },
  surveyArea: { type: Object, default: null },
  takeoffPoint: { type: Object, default: null },
  landingPoint: { type: Object, default: null }
})
const emit = defineEmits(['site-geometry', 'drone-geometry', 'task-boundary-geometry', 'create-site'])

const mapHost = ref(null)
const mapReady = ref(false)
const loadError = ref('')
const notice = ref('先选择绘制工具，再在作业区地图上点击。坐标按 WGS84 保存。')
const mode = ref('')
const selectedSite = ref(0)
const draft = ref([])
const drawingSiteIndex = ref(null)
const selectedSiteType = computed(() => props.sites[selectedSite.value]?.siteType || '')
const canDrawPoint = computed(() => mapReady.value && selectedSiteType.value === 'POINT')
const canDrawLine = computed(() => mapReady.value && selectedSiteType.value === 'LINE')
const showSelectedSubarea = computed(() => {
  const workAreaBoundary = props.workAreaBoundary || props.boundary
  return Boolean(props.boundary && workAreaBoundary && !sameGeometry(props.boundary, workAreaBoundary))
})
const showCustomTaskBoundary = computed(() => {
  const workAreaBoundary = props.workAreaBoundary || props.boundary
  const taskBoundary = props.taskBoundary || props.boundary
  return Boolean(taskBoundary && !sameGeometry(taskBoundary, props.boundary)
    && !sameGeometry(taskBoundary, workAreaBoundary))
})

let AMap = null
let map = null
let renderedOverlays = []
let boundaryOverlays = []
let initialViewportSet = false

const PI = Math.PI
const EARTH_RADIUS = 6378245.0
const ECCENTRICITY = 0.00669342162296594323

function outsideChina([longitude, latitude]) {
  return longitude < 72.004 || longitude > 137.8347 || latitude < 0.8293 || latitude > 55.8271
}

function transformLatitude(x, y) {
  let value = -100 + 2 * x + 3 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x))
  value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3
  value += (20 * Math.sin(y * PI) + 40 * Math.sin(y / 3 * PI)) * 2 / 3
  value += (160 * Math.sin(y / 12 * PI) + 320 * Math.sin(y * PI / 30)) * 2 / 3
  return value
}

function transformLongitude(x, y) {
  let value = 300 + x + 2 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x))
  value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3
  value += (20 * Math.sin(x * PI) + 40 * Math.sin(x / 3 * PI)) * 2 / 3
  value += (150 * Math.sin(x / 12 * PI) + 300 * Math.sin(x / 30 * PI)) * 2 / 3
  return value
}

function wgs84ToGcj02(point) {
  const longitude = Number(point?.[0])
  const latitude = Number(point?.[1])
  if (!Number.isFinite(longitude) || !Number.isFinite(latitude) || outsideChina([longitude, latitude])) {
    return [longitude, latitude]
  }

  let latitudeOffset = transformLatitude(longitude - 105, latitude - 35)
  let longitudeOffset = transformLongitude(longitude - 105, latitude - 35)
  const latitudeRadians = latitude / 180 * PI
  const sinLatitude = Math.sin(latitudeRadians)
  const magic = 1 - ECCENTRICITY * sinLatitude * sinLatitude
  const sqrtMagic = Math.sqrt(magic)
  latitudeOffset = latitudeOffset * 180 / ((EARTH_RADIUS * (1 - ECCENTRICITY)) / (magic * sqrtMagic) * PI)
  longitudeOffset = longitudeOffset * 180 / (EARTH_RADIUS / sqrtMagic * Math.cos(latitudeRadians) * PI)
  return [longitude + longitudeOffset, latitude + latitudeOffset]
}

function gcj02ToWgs84(point) {
  const target = [Number(point?.[0]), Number(point?.[1])]
  if (!target.every(Number.isFinite) || outsideChina(target)) return target

  let guess = [...target]
  for (let index = 0; index < 6; index += 1) {
    const converted = wgs84ToGcj02(guess)
    guess = [guess[0] + target[0] - converted[0], guess[1] + target[1] - converted[1]]
  }
  return guess
}

function ringsFromGeometry(geometry) {
  if (geometry?.type === 'Polygon') return geometry.coordinates?.slice(0, 1) ?? []
  if (geometry?.type === 'MultiPolygon') return (geometry.coordinates ?? []).map(polygon => polygon?.[0]).filter(Boolean)
  return []
}

function mapPath(points = []) {
  return points
    .filter(point => Array.isArray(point) && point.length >= 2)
    .map(wgs84ToGcj02)
  }

function pointInRing(point, ring) {
  if (!Array.isArray(ring) || ring.length < 4) return false
  const [x, y] = point
  let inside = false
  for (let i = 0, j = ring.length - 1; i < ring.length; j = i, i += 1) {
    const [xi, yi] = ring[i] || []
    const [xj, yj] = ring[j] || []
    if (![xi, yi, xj, yj].every(Number.isFinite)) continue
    const crosses = (yi > y) !== (yj > y)
      && x < ((xj - xi) * (y - yi)) / ((yj - yi) || Number.EPSILON) + xi
    if (crosses) inside = !inside
  }
  return inside
}

function pointWithinBoundary(point, geometry) {
  return ringsFromGeometry(geometry).some(ring => pointInRing(point, ring))
}

function coordinateIsAllowed(point) {
  const boundary = mode.value === 'takeoff' || mode.value === 'landing' || mode.value === 'taskBoundary'
    ? props.boundary
    : (props.taskBoundary || props.boundary)
  return !boundary || pointWithinBoundary(point, boundary)
}

function addPointMarker(overlays, point, label, color) {
  if (!Array.isArray(point) || point.length < 2 || !point.every(Number.isFinite)) return
  overlays.push(new AMap.Marker({
    position: wgs84ToGcj02(point),
    title: label,
    label: { content: label, direction: 'top' },
    offset: new AMap.Pixel(-8, -8),
    zIndex: 120,
    bubble: true,
    icon: new AMap.Icon({
      size: new AMap.Size(20, 20),
      imageSize: new AMap.Size(20, 20),
      image: `data:image/svg+xml;charset=UTF-8,${encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"><circle cx="10" cy="10" r="7" fill="${color}" stroke="white" stroke-width="3"/></svg>`)}`
    })
  }))
}

function sameGeometry(first, second) {
  return Boolean(first && second && JSON.stringify(first) === JSON.stringify(second))
}

function addBoundaryOverlay(geometry, style) {
  if (!geometry) return
  for (const ring of ringsFromGeometry(geometry)) {
    const overlay = new AMap.Polygon({ path: mapPath(ring), ...style })
    renderedOverlays.push(overlay)
    boundaryOverlays.push(overlay)
  }
}

function redrawOverlays() {
  if (!map || !AMap) return
  if (renderedOverlays.length) map.remove(renderedOverlays)
  renderedOverlays = []
  boundaryOverlays = []

  const workAreaBoundary = props.workAreaBoundary || props.boundary
  const scopeBoundary = props.boundary
  const taskBoundary = props.taskBoundary || scopeBoundary
  addBoundaryOverlay(workAreaBoundary, {
      strokeColor: '#788b7c',
      strokeWeight: 2,
      strokeStyle: 'dashed',
      fillColor: '#aeb8b0',
      fillOpacity: 0.025,
      bubble: true,
      zIndex: 20
  })

  if (!sameGeometry(scopeBoundary, workAreaBoundary)) {
    addBoundaryOverlay(scopeBoundary, {
      strokeColor: '#7668a8', strokeWeight: 3, strokeStyle: 'dashed',
      fillColor: '#9b8ccc', fillOpacity: 0.12, bubble: true, zIndex: 25
    })
  }

  if (!sameGeometry(taskBoundary, scopeBoundary) && !sameGeometry(taskBoundary, workAreaBoundary)) {
    addBoundaryOverlay(taskBoundary, {
      strokeColor: '#277345', strokeWeight: 3,
      fillColor: '#66a879', fillOpacity: 0.16, bubble: true, zIndex: 30
    })
  }

  for (const ring of ringsFromGeometry(props.surveyArea)) {
    renderedOverlays.push(new AMap.Polygon({
      path: mapPath(ring),
      strokeColor: '#267345',
      strokeWeight: 3,
      fillColor: '#58a96a',
      fillOpacity: 0.26,
      bubble: true,
      zIndex: 40
    }))
  }

  props.sites.forEach((site, index) => {
    if (site.geometry?.type === 'Point') {
      const point = site.geometry.coordinates?.map(Number)
      addPointMarker(renderedOverlays, point, site.code || `P${index + 1}`, '#315dbe')
    } else if (site.geometry?.type === 'LineString') {
      renderedOverlays.push(new AMap.Polyline({
        path: mapPath(site.geometry.coordinates),
        strokeColor: '#315dbe',
        strokeWeight: 5,
        lineJoin: 'round',
        bubble: true,
        zIndex: 70
      }))
    }
  })

  if (mode.value === 'surveyArea' && draft.value.length > 2) {
    const previewRing = [...draft.value, draft.value[0]]
    renderedOverlays.push(new AMap.Polygon({
      path: mapPath(previewRing),
      strokeColor: '#d68c16',
      strokeWeight: 3,
      strokeStyle: 'dashed',
      fillColor: '#f0bb56',
      fillOpacity: 0.18,
      bubble: true,
      zIndex: 90
    }))
  } else if (mode.value === 'taskBoundary' && draft.value.length > 2) {
    renderedOverlays.push(new AMap.Polygon({
      path: mapPath([...draft.value, draft.value[0]]),
      strokeColor: '#d68c16',
      strokeWeight: 3,
      strokeStyle: 'dashed',
      fillColor: '#f0bb56',
      fillOpacity: 0.2,
      bubble: true,
      zIndex: 90
    }))
  } else if (draft.value.length > 1) {
    renderedOverlays.push(new AMap.Polyline({
      path: mapPath(draft.value),
      strokeColor: '#d68c16',
      strokeWeight: 4,
      strokeStyle: 'dashed',
      bubble: true,
      zIndex: 90
    }))
  }
  draft.value.forEach(point => addPointMarker(renderedOverlays, point, '', '#e29b23'))

  const takeoff = props.takeoffPoint?.type === 'Point' ? props.takeoffPoint.coordinates?.map(Number) : null
  const landing = props.landingPoint?.type === 'Point' ? props.landingPoint.coordinates?.map(Number) : null
  if (takeoff) addPointMarker(renderedOverlays, takeoff, '起飞', '#257a47')
  if (landing) addPointMarker(renderedOverlays, landing, '降落', '#a34335')

  if (renderedOverlays.length) map.add(renderedOverlays)
  if (mapReady.value && !initialViewportSet && boundaryOverlays.length) {
    map.setFitView(boundaryOverlays, false, [48, 48, 48, 48])
    initialViewportSet = true
  }
}

function roundedWgs84(gcjPoint) {
  const point = gcj02ToWgs84(gcjPoint)
  return point.map(value => Number(value.toFixed(7)))
}

function onMapClick(event) {
  if (!mode.value || !event?.lnglat) return
  const coordinate = roundedWgs84([event.lnglat.getLng(), event.lnglat.getLat()])
  if (!coordinateIsAllowed(coordinate)) {
    notice.value = mode.value === 'takeoff' || mode.value === 'landing'
      ? '起降点必须位于已授权的作业区内。'
      : '该位置超出当前任务执行边界，请在边界内绘制。'
    return
  }
  if (mode.value === 'sitePoint' || mode.value === 'takeoff' || mode.value === 'landing') {
    const geometry = { type: 'Point', coordinates: coordinate }
    if (mode.value === 'sitePoint') emit('site-geometry', { index: Number(selectedSite.value), siteType: 'POINT', geometry })
    else emit('drone-geometry', { target: mode.value === 'takeoff' ? 'takeoffPoint' : 'landingPoint', geometry })
    notice.value = `已设置坐标：${coordinate[0]}, ${coordinate[1]}（WGS84）`
    mode.value = ''
    map?.setDefaultCursor('default')
    return
  }
  draft.value.push(coordinate)
  redrawOverlays()
  const minimum = mode.value === 'surveyArea' || mode.value === 'taskBoundary' ? 3 : 2
  notice.value = `已添加第 ${draft.value.length} 个${props.executionMethod === 'DRONE' ? '样线' : '路线'}节点；${draft.value.length < minimum ? `还需 ${minimum - draft.value.length} 个节点` : '可以完成绘制'}。`
}

function begin(nextMode) {
  if (!mapReady.value || !props.editable) return
  if (nextMode === mode.value) {
    cancelDrawing()
    return
  }
  if (draft.value.length && ['siteLine', 'surveyArea', 'taskBoundary'].includes(nextMode)) {
    notice.value = '当前绘制已有节点；请先完成、撤销或取消，再切换工具。'
    return
  }
  if (nextMode === 'sitePoint' && !canDrawPoint.value) {
    notice.value = !props.sites.length ? '请先添加计划点，再绘制样点。' : '当前计划项是样线；请在“正在编辑”中选择样点，或修改计划点类型。'
    return
  }
  if (nextMode === 'siteLine' && !canDrawLine.value) {
    notice.value = !props.sites.length ? '请先添加计划点，再绘制样线。' : '当前计划项是样点；请在“正在编辑”中选择样线，或修改计划点类型。'
    return
  }
  mode.value = nextMode
  draft.value = []
  drawingSiteIndex.value = nextMode === 'siteLine' ? Number(selectedSite.value) : null
  map.setDefaultCursor('crosshair')
  redrawOverlays()
  notice.value = nextMode === 'siteLine' ? `正在编辑 ${props.sites[selectedSite.value]?.code || `计划项 ${selectedSite.value + 1}`}；依次点击地图添加${props.executionMethod === 'DRONE' ? '计划样线' : '走查路线'}节点。`
    : nextMode === 'surveyArea' ? '依次点击地图添加无人机普查区边界点；至少 3 点后完成。'
      : nextMode === 'taskBoundary' ? '在作业区或分区范围内依次点击任务边界顶点；至少 3 点后完成。'
      : nextMode === 'sitePoint' ? `正在编辑 ${props.sites[selectedSite.value]?.code || `计划点 ${selectedSite.value + 1}`}；请在地图上点击样点位置。`
        : nextMode === 'takeoff' ? '请在地图上点击起飞位置。'
          : '请在地图上点击降落位置。'
}

async function beginLineDrawing() {
  if (!mapReady.value || !props.editable) return
  if (draft.value.length && mode.value !== 'siteLine') {
    notice.value = '请先完成、撤销或取消当前绘制，再开始路线。'
    return
  }

  let index = selectedSite.value
  if (props.sites[index]?.siteType !== 'LINE') {
    index = props.sites.findIndex(site => site.siteType === 'LINE')
    if (index < 0) {
      emit('create-site', 'LINE')
      await nextTick()
      index = props.sites.length - 1
    }
    if (index < 0 || props.sites[index]?.siteType !== 'LINE') {
      notice.value = '无法新增路线计划项，请重试。'
      return
    }
    selectedSite.value = index
  }
  begin('siteLine')
}

function undoVertex() {
  if (!draft.value.length) return
  draft.value.pop()
  redrawOverlays()
  notice.value = draft.value.length ? `已撤销最后一个节点；当前共 ${draft.value.length} 个。` : '节点已清空，请继续绘制或取消。'
}

function cancelDrawing() {
  mode.value = ''
  draft.value = []
  drawingSiteIndex.value = null
  map?.setDefaultCursor('default')
  redrawOverlays()
  notice.value = '已取消当前绘制；原有计划数据未修改。'
}

function onEscape(event) {
  if (event.key === 'Escape' && mode.value) cancelDrawing()
}

function finishDrawing() {
  if (mode.value === 'siteLine') {
    if (draft.value.length < 2) {
      notice.value = '样线至少需要 2 个节点。'
      return
    }
    emit('site-geometry', {
      index: Number(drawingSiteIndex.value ?? selectedSite.value),
      siteType: 'LINE',
      geometry: { type: 'LineString', coordinates: [...draft.value] }
    })
  } else if (mode.value === 'surveyArea') {
    if (draft.value.length < 3) {
      notice.value = '巡查区至少需要 3 个边界点。'
      return
    }
    const ring = [...draft.value, draft.value[0]]
    emit('drone-geometry', { target: 'surveyArea', geometry: { type: 'Polygon', coordinates: [ring] } })
  } else if (mode.value === 'taskBoundary') {
    if (draft.value.length < 3) {
      notice.value = '任务边界至少需要 3 个顶点。'
      return
    }
    const ring = [...draft.value, draft.value[0]]
    emit('task-boundary-geometry', { type: 'Polygon', coordinates: [ring] })
  } else {
    return
  }
  notice.value = `${props.executionMethod === 'DRONE' ? '计划样线' : '走查路线'}已写入计划草稿，请保存后发布。`
  mode.value = ''
  draft.value = []
  drawingSiteIndex.value = null
  map?.setDefaultCursor('default')
  redrawOverlays()
}

async function initializeMap() {
  try {
    AMap = await loadAmap()
    map = new AMap.Map(mapHost.value, {
      viewMode: '2D',
      zoom: 14,
      center: [116.4, 39.9],
      resizeEnable: true
    })
    map.on('click', onMapClick)
    map.on('complete', () => {
      map.addControl(new AMap.Scale())
      map.addControl(new AMap.ToolBar({ position: 'RT' }))
      mapReady.value = true
      redrawOverlays()
      notice.value = '高德地图已加载。底图使用 GCJ-02，业务 GeoJSON 继续按 WGS84 保存。'
    })
  } catch (error) {
    loadError.value = error?.message || '高德地图加载失败，请检查网络与密钥配置。'
  }
}

watch(
  () => [props.boundary, props.workAreaBoundary, props.taskBoundary, props.sites, props.surveyArea, props.takeoffPoint, props.landingPoint],
  redrawOverlays,
  { deep: true }
)
watch(() => props.sites.length, (length, previousLength) => {
  if (length > previousLength && previousLength > 0) selectedSite.value = length - 1
  if (selectedSite.value >= length) selectedSite.value = Math.max(0, length - 1)
})

onMounted(initializeMap)
onMounted(() => window.addEventListener('keydown', onEscape))
onUnmounted(() => {
  window.removeEventListener('keydown', onEscape)
  if (map) {
    map.off('click', onMapClick)
    map.destroy()
  }
  map = null
})
</script>

<template>
  <section class="map-card">
    <div class="map-heading">
      <div><h3>{{ executionMethod === 'DRONE' ? '无人机任务地图' : '地面调查任务地图' }}</h3><p>灰色虚线为完整作业区，紫色虚线为选中分区，绿色实线为自定义任务边界；计划坐标按 WGS84 保存。</p></div>
      <label v-if="sites.length" class="site-select">正在编辑
        <select v-model.number="selectedSite" :disabled="mode === 'siteLine' && draft.length > 0">
        <option v-for="(site, index) in sites" :key="`${site.code}-${index}`" :value="index">{{ site.code || `计划项 ${index + 1}` }} · {{ site.siteType === 'LINE' ? (executionMethod === 'DRONE' ? '计划样线' : '走查路线') : '走查点' }}</option>
        </select>
      </label>
    </div>
    <p v-if="!sites.length" class="tool-hint">{{ executionMethod === 'DRONE' ? '添加计划样线后，在地图上绘制路线。' : '添加走查点或将类型切换为“走查路线”，再在地图上绘制。' }}</p>
    <p v-else-if="selectedSiteType === 'LINE'" class="tool-hint">当前目标为{{ executionMethod === 'DRONE' ? '计划样线' : '走查路线' }}；依次点击路线节点，至少 2 点后完成。</p>
    <p v-else class="tool-hint">当前目标为地面走查点；路线按钮会自动选中已有路线，没有路线时会先新增一条。</p>
    <div class="map-toolbar">
      <button type="button" :disabled="!editable || !mapReady || !canDrawPoint || (draft.length > 0 && mode !== 'sitePoint')" :aria-pressed="mode === 'sitePoint'" :class="{ active: mode === 'sitePoint' }" @click="begin('sitePoint')">设置走查点</button>
      <button type="button" :disabled="!editable || !mapReady || (draft.length > 0 && mode !== 'siteLine')" :aria-pressed="mode === 'siteLine'" :class="{ active: mode === 'siteLine' }" @click="beginLineDrawing">{{ executionMethod === 'DRONE' ? '绘制计划样线' : '绘制走查路线' }}</button>
      <button type="button" :disabled="!editable || !mapReady || (draft.length > 0 && mode !== 'taskBoundary')" :aria-pressed="mode === 'taskBoundary'" :class="{ active: mode === 'taskBoundary' }" @click="begin('taskBoundary')">设置任务边界</button>
      <button v-if="executionMethod === 'DRONE'" type="button" :disabled="!editable || !mapReady || (draft.length > 0 && mode !== 'surveyArea')" :aria-pressed="mode === 'surveyArea'" :class="{ active: mode === 'surveyArea' }" @click="begin('surveyArea')">绘制普查区域</button>
      <button v-if="executionMethod === 'DRONE'" type="button" :disabled="!editable || !mapReady || (draft.length > 0 && ['siteLine','surveyArea','taskBoundary'].includes(mode))" :aria-pressed="mode === 'takeoff'" :class="{ active: mode === 'takeoff' }" @click="begin('takeoff')">设置起飞点</button>
      <button v-if="executionMethod === 'DRONE'" type="button" :disabled="!editable || !mapReady || (draft.length > 0 && ['siteLine','surveyArea','taskBoundary'].includes(mode))" :aria-pressed="mode === 'landing'" :class="{ active: mode === 'landing' }" @click="begin('landing')">设置降落点</button>
      <button v-if="editable && ['siteLine', 'surveyArea', 'taskBoundary'].includes(mode)" type="button" :disabled="draft.length < (mode === 'siteLine' ? 2 : 3)" class="finish" @click="finishDrawing">完成绘制</button>
      <button v-if="editable && ['siteLine', 'surveyArea', 'taskBoundary'].includes(mode)" type="button" :disabled="!draft.length" @click="undoVertex">撤销上一步</button>
      <button v-if="editable && mode" type="button" class="cancel" @click="cancelDrawing">取消绘制（Esc）</button>
    </div>
    <p class="map-notice" role="status">{{ notice }}</p>
    <div ref="mapHost" class="map-canvas" role="application" aria-label="高德任务区域计划绘制地图">
      <div v-if="loadError" class="map-unavailable" role="alert">{{ loadError }}</div>
      <div v-else-if="!mapReady" class="map-loading" role="status">正在连接高德地图…</div>
    </div>
    <div class="map-legend"><span><i class="boundary-key" />完整作业区</span><span v-if="showSelectedSubarea"><i class="scope-boundary-key" />选中分区</span><span v-if="showCustomTaskBoundary"><i class="task-boundary-key" />自定义任务边界</span><span><i class="site-key" />{{ executionMethod === 'DRONE' ? '计划样线' : '走查点' }}</span><span v-if="executionMethod === 'DRONE'"><i class="drone-key" />普查区域</span><span v-if="executionMethod === 'DRONE'"><i class="takeoff-key" />起飞点</span><span v-if="executionMethod === 'DRONE'"><i class="landing-key" />降落点</span></div>
  </section>
</template>

<style scoped>
.map-card{margin:18px 0;padding:16px;background:#fff;border:1px solid #dce6dd;border-radius:10px}.map-heading{display:flex;justify-content:space-between;align-items:flex-start;gap:16px}.map-heading h3{margin:0}.map-heading p{margin:5px 0;color:#617166;font-size:13px}.site-select{display:grid;gap:5px;font-size:12px;color:#52665a}.site-select select{max-width:240px;padding:8px;border:1px solid #cbd8ce;border-radius:5px;background:#fff}.tool-hint{margin:8px 0;color:#52665a;font-size:13px}.map-toolbar{display:flex;flex-wrap:wrap;gap:8px;margin:12px 0}.map-toolbar button{background:#eaf2eb;color:#225d3e;padding:8px 11px}.map-toolbar .active,.map-toolbar .finish{background:#225d3e;color:#fff}.map-toolbar .cancel{background:#fff0ef;color:#8b342f}.map-toolbar button:disabled{opacity:.5;cursor:not-allowed}.map-notice{margin:0 0 9px;color:#63756a;font-size:13px}.map-canvas{position:relative;z-index:0;width:100%;height:440px;min-height:300px;overflow:hidden;border:1px solid #d3e0d5;border-radius:8px;background:#eef2ee}.map-unavailable,.map-loading{position:absolute;inset:0;display:grid;place-content:center;padding:24px;text-align:center;color:#52665a;background:#f3f6f3}.map-unavailable{color:#842f2b;background:#fff3f2}.map-legend{display:flex;flex-wrap:wrap;gap:14px;margin-top:10px;color:#52665a;font-size:12px}.map-legend span{display:flex;align-items:center;gap:6px}.map-legend i{display:inline-block;width:12px;height:12px;border-radius:3px}.boundary-key{background:#f2f5f2;border:2px dashed #788b7c}.scope-boundary-key{background:#f3effc;border:2px dashed #7668a8}.task-boundary-key{background:#dceee0;border:2px solid #277345}.site-key{background:#315dbe}.drone-key{background:#59a86b}.takeoff-key{background:#257a47}.landing-key{background:#a34335}@media(max-width:700px){.map-heading{flex-direction:column}.map-canvas{height:360px;min-height:260px}}
</style>
