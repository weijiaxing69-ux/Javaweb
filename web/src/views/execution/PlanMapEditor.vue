<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  boundary: { type: Object, default: null },
  sites: { type: Array, default: () => [] },
  surveyArea: { type: Object, default: null },
  takeoffPoint: { type: Object, default: null },
  landingPoint: { type: Object, default: null }
})
const emit = defineEmits(['site-geometry', 'drone-geometry'])
const mode = ref('')
const selectedSite = ref(0)
const draft = ref([])
const notice = ref('先选择绘制工具，再在作业区地图上点击。坐标按 WGS84 保存。')

const rings = computed(() => {
  const geometry = props.boundary
  if (!geometry) return []
  if (geometry.type === 'Polygon') return geometry.coordinates?.slice(0, 1) ?? []
  if (geometry.type === 'MultiPolygon') return (geometry.coordinates ?? []).map(polygon => polygon?.[0]).filter(Boolean)
  return []
})
const allBoundaryPoints = computed(() => rings.value.flat().filter(point => Array.isArray(point) && point.length >= 2))
const bounds = computed(() => {
  const points = allBoundaryPoints.value
  if (!points.length) return { minLon: 116.29, maxLon: 116.32, minLat: 39.99, maxLat: 40.02 }
  const lons = points.map(point => Number(point[0]))
  const lats = points.map(point => Number(point[1]))
  const lonSpan = Math.max(0.0001, Math.max(...lons) - Math.min(...lons))
  const latSpan = Math.max(0.0001, Math.max(...lats) - Math.min(...lats))
  return {
    minLon: Math.min(...lons) - lonSpan * 0.08,
    maxLon: Math.max(...lons) + lonSpan * 0.08,
    minLat: Math.min(...lats) - latSpan * 0.08,
    maxLat: Math.max(...lats) + latSpan * 0.08
  }
})

function project(point) {
  if (!Array.isArray(point) || point.length < 2) return [0, 0]
  const b = bounds.value
  const x = 35 + ((Number(point[0]) - b.minLon) / (b.maxLon - b.minLon)) * 930
  const y = 665 - ((Number(point[1]) - b.minLat) / (b.maxLat - b.minLat)) * 630
  return [x, y]
}
function svgPoints(points = []) { return points.map(point => project(point).join(',')).join(' ') }
function geometryPolygon(geometry) {
  if (!geometry) return []
  return geometry.type === 'Polygon' ? geometry.coordinates?.[0] ?? [] : []
}
function geometryLine(geometry) {
  if (!geometry) return []
  if (geometry.type === 'LineString') return geometry.coordinates ?? []
  return geometry.type === 'Polygon' ? geometry.coordinates?.[0] ?? [] : []
}
function pointFromGeometry(geometry) {
  return geometry?.type === 'Point' ? geometry.coordinates : null
}
function clickPosition(event) {
  const rect = event.currentTarget.getBoundingClientRect()
  const x = ((event.clientX - rect.left) / rect.width) * 1000
  const y = ((event.clientY - rect.top) / rect.height) * 700
  const b = bounds.value
  const longitude = b.minLon + ((x - 35) / 930) * (b.maxLon - b.minLon)
  const latitude = b.minLat + ((665 - y) / 630) * (b.maxLat - b.minLat)
  return [Number(longitude.toFixed(7)), Number(latitude.toFixed(7))]
}
function begin(nextMode) {
  if ((nextMode === 'sitePoint' || nextMode === 'siteLine') && !props.sites.length) {
    notice.value = '请先添加计划点，再选择要绘制的样点或样线。'
    return
  }
  if (nextMode === 'sitePoint' && props.sites[selectedSite.value]?.siteType === 'LINE') {
    notice.value = '当前计划项是样线，请先在计划点卡片中改为样点。'
    return
  }
  if (nextMode === 'siteLine' && props.sites[selectedSite.value]?.siteType !== 'LINE') {
    notice.value = '当前计划项是样点，请先在计划点卡片中改为样线。'
    return
  }
  mode.value = nextMode
  draft.value = []
  notice.value = nextMode === 'siteLine' ? '依次点击地图添加样线节点，至少 2 个点后按“完成绘制”。'
    : nextMode === 'surveyArea' ? '依次点击地图绘制巡查区边界，至少 3 个点后按“完成绘制”。'
      : '请在地图上点击目标位置。'
}
function onMapClick(event) {
  if (!mode.value) return
  const coordinate = clickPosition(event)
  if (mode.value === 'sitePoint' || mode.value === 'takeoff' || mode.value === 'landing') {
    const geometry = { type: 'Point', coordinates: coordinate }
    if (mode.value === 'sitePoint') emit('site-geometry', { index: Number(selectedSite.value), siteType: 'POINT', geometry })
    else emit('drone-geometry', { target: mode.value === 'takeoff' ? 'takeoffPoint' : 'landingPoint', geometry })
    notice.value = `已设置坐标：${coordinate[0]}, ${coordinate[1]}`
    mode.value = ''
    return
  }
  draft.value.push(coordinate)
  notice.value = `已添加 ${draft.value.length} 个节点。`
}
function finishDrawing() {
  if (mode.value === 'siteLine') {
    if (draft.value.length < 2) return notice.value = '样线至少需要 2 个节点。'
    emit('site-geometry', { index: Number(selectedSite.value), siteType: 'LINE', geometry: { type: 'LineString', coordinates: [...draft.value] } })
  } else if (mode.value === 'surveyArea') {
    if (draft.value.length < 3) return notice.value = '巡查区至少需要 3 个边界点。'
    const ring = [...draft.value, draft.value[0]]
    emit('drone-geometry', { target: 'surveyArea', geometry: { type: 'Polygon', coordinates: [ring] } })
  } else return
  notice.value = '绘制结果已写入计划草稿，请保存后发布。'
  mode.value = ''
  draft.value = []
}
</script>

<template>
  <section class="map-card">
    <div class="map-heading">
      <div><h3>巡查地图</h3><p>绿色边界来自任务服务；计划点、巡查区和起降点会保存为 GeoJSON。</p></div>
      <label v-if="sites.length" class="site-select">正在编辑
        <select v-model.number="selectedSite">
          <option v-for="(site, index) in sites" :key="`${site.code}-${index}`" :value="index">{{ site.code || `计划点 ${index + 1}` }} · {{ site.siteType === 'LINE' ? '样线' : '样点' }}</option>
        </select>
      </label>
    </div>
    <div class="map-toolbar">
      <button type="button" :class="{ active: mode === 'sitePoint' }" @click="begin('sitePoint')">绘制样点</button>
      <button type="button" :class="{ active: mode === 'siteLine' }" @click="begin('siteLine')">绘制样线</button>
      <button type="button" :class="{ active: mode === 'surveyArea' }" @click="begin('surveyArea')">绘制无人机巡查区</button>
      <button type="button" :class="{ active: mode === 'takeoff' }" @click="begin('takeoff')">设置起飞点</button>
      <button type="button" :class="{ active: mode === 'landing' }" @click="begin('landing')">设置降落点</button>
      <button v-if="mode === 'siteLine' || mode === 'surveyArea'" type="button" class="finish" @click="finishDrawing">完成绘制</button>
    </div>
    <p class="map-notice" role="status">{{ notice }}</p>
    <svg class="map-canvas" viewBox="0 0 1000 700" role="img" aria-label="任务区域计划绘制地图" @click="onMapClick">
      <defs><pattern id="plan-grid" width="50" height="50" patternUnits="userSpaceOnUse"><path d="M 50 0 L 0 0 0 50" fill="none" stroke="#e7eee8" stroke-width="1" /></pattern></defs>
      <rect x="0" y="0" width="1000" height="700" fill="url(#plan-grid)" />
      <polygon v-for="(ring, index) in rings" :key="index" :points="svgPoints(ring)" class="task-boundary" />
      <polygon v-if="geometryPolygon(surveyArea).length" :points="svgPoints(geometryPolygon(surveyArea))" class="drone-area" />
      <polyline v-for="(site, index) in sites.filter(item => item.geometry?.type === 'LineString')" :key="`line-${index}`" :points="svgPoints(site.geometry.coordinates)" class="site-line" />
      <g v-for="(site, index) in sites" :key="`site-${index}`">
        <circle v-if="pointFromGeometry(site.geometry)" :cx="project(pointFromGeometry(site.geometry))[0]" :cy="project(pointFromGeometry(site.geometry))[1]" r="10" class="site-point" />
        <text v-if="pointFromGeometry(site.geometry)" :x="project(pointFromGeometry(site.geometry))[0] + 14" :y="project(pointFromGeometry(site.geometry))[1] - 12" class="map-label">{{ site.code || `P${index + 1}` }}</text>
      </g>
      <polyline v-if="draft.length > 1" :points="svgPoints(draft)" class="draft-line" />
      <circle v-for="(point, index) in draft" :key="`draft-${index}`" :cx="project(point)[0]" :cy="project(point)[1]" r="7" class="draft-point" />
      <circle v-if="pointFromGeometry(takeoffPoint)" :cx="project(pointFromGeometry(takeoffPoint))[0]" :cy="project(pointFromGeometry(takeoffPoint))[1]" r="11" class="takeoff-point" />
      <text v-if="pointFromGeometry(takeoffPoint)" :x="project(pointFromGeometry(takeoffPoint))[0] + 12" :y="project(pointFromGeometry(takeoffPoint))[1] + 22" class="map-label">起飞</text>
      <circle v-if="pointFromGeometry(landingPoint)" :cx="project(pointFromGeometry(landingPoint))[0]" :cy="project(pointFromGeometry(landingPoint))[1]" r="11" class="landing-point" />
      <text v-if="pointFromGeometry(landingPoint)" :x="project(pointFromGeometry(landingPoint))[0] + 12" :y="project(pointFromGeometry(landingPoint))[1] + 22" class="map-label">降落</text>
    </svg>
    <div class="map-legend"><span><i class="boundary-key" />任务边界</span><span><i class="site-key" />样点</span><span><i class="drone-key" />巡查区</span><span><i class="takeoff-key" />起飞点</span><span><i class="landing-key" />降落点</span></div>
  </section>
</template>

<style scoped>
.map-card{margin:18px 0;padding:16px;background:#fff;border:1px solid #dce6dd;border-radius:10px}.map-heading{display:flex;justify-content:space-between;align-items:flex-start;gap:16px}.map-heading h3{margin:0}.map-heading p{margin:5px 0;color:#617166;font-size:13px}.site-select{display:grid;gap:5px;font-size:12px;color:#52665a}.site-select select{max-width:240px;padding:8px;border:1px solid #cbd8ce;border-radius:5px;background:#fff}.map-toolbar{display:flex;flex-wrap:wrap;gap:8px;margin:12px 0}.map-toolbar button{background:#eaf2eb;color:#225d3e;padding:8px 11px}.map-toolbar .active,.map-toolbar .finish{background:#225d3e;color:#fff}.map-notice{margin:0 0 9px;color:#63756a;font-size:13px}.map-canvas{display:block;width:100%;aspect-ratio:10/7;border:1px solid #d3e0d5;border-radius:8px;background:#f8fbf8;cursor:crosshair;touch-action:manipulation}.task-boundary{fill:#82ae8320;stroke:#3b7750;stroke-width:4;stroke-dasharray:10 6}.drone-area{fill:#59a86b35;stroke:#2b7843;stroke-width:4}.site-line{fill:none;stroke:#315dbe;stroke-width:5}.site-point{fill:#315dbe;stroke:#fff;stroke-width:4}.map-label{font:700 20px system-ui,sans-serif;fill:#20352a;paint-order:stroke;stroke:#fff;stroke-width:5;stroke-linejoin:round}.draft-line{fill:none;stroke:#d68c16;stroke-width:5;stroke-dasharray:8 5}.draft-point{fill:#e29b23;stroke:#fff;stroke-width:3}.takeoff-point{fill:#257a47;stroke:#fff;stroke-width:4}.landing-point{fill:#a34335;stroke:#fff;stroke-width:4}.map-legend{display:flex;flex-wrap:wrap;gap:14px;margin-top:10px;color:#52665a;font-size:12px}.map-legend span{display:flex;align-items:center;gap:6px}.map-legend i{display:inline-block;width:12px;height:12px;border-radius:3px}.boundary-key{background:#3b7750}.site-key{background:#315dbe}.drone-key{background:#59a86b}.takeoff-key{background:#257a47}.landing-key{background:#a34335}@media(max-width:700px){.map-heading{flex-direction:column}.map-canvas{min-height:260px}}
</style>
