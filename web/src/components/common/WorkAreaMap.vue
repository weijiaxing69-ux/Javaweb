<script setup>
/**
 * 作业区分布地图：与野外作业边界、无人机计划共用同一套高德底图。
 * 数据按 WGS84 传入，内部转换成 GCJ02 再上屏。
 * 作业区显示实线边界，分区显示虚线边界，中心点用胶囊标记标名称。
 */
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { loadAmap } from '../../integrations/amap.js'
import { wgs84ToGcj02 } from '../../integrations/coordinates.js'

const props = defineProps({
  areas: { type: Array, default: () => [] },
  subareas: { type: Array, default: () => [] },
  selectedId: { type: [String, Number], default: null },
  height: { type: String, default: '360px' }
})
const emit = defineEmits(['select'])

const el = ref(null)
const error = ref('')
let AMap
let map
let overlays = []

function escapeHtml(value) {
  return String(value ?? '').replace(/[&<>"']/g, char => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  })[char])
}

/** 边界可能是 JSON 字符串，也可能是对象；统一解析成 GeoJSON。 */
function geometryOf(value) {
  if (!value) return null
  if (typeof value === 'string') {
    try { return JSON.parse(value) } catch { return null }
  }
  return value
}

function toGcj(point) {
  return wgs84ToGcj02([Number(point[0]), Number(point[1])])
}

/** 把一条作业区的边界画成多边形或圆。 */
function drawBoundary(geometry, style, onClick) {
  if (!geometry) return false
  if (geometry.type === 'Polygon') {
    const rings = geometry.coordinates ?? []
    for (const ring of rings) {
      if (ring.length < 3) continue
      const polygon = new AMap.Polygon({ path: ring.map(toGcj), ...style })
      if (onClick) polygon.on('click', onClick)
      overlays.push(polygon)
    }
    return rings.length > 0
  }
  if (geometry.type === 'Point' && Number(geometry.radiusMeters) > 0) {
    const circle = new AMap.Circle({
      center: toGcj(geometry.coordinates),
      radius: Number(geometry.radiusMeters),
      ...style
    })
    if (onClick) circle.on('click', onClick)
    overlays.push(circle)
    return true
  }
  return false
}

function render(fit = false) {
  if (!map || !AMap) return
  if (overlays.length) map.remove(overlays)
  overlays = []
  const fitTargets = []

  // 作业区：实线填充
  for (const area of props.areas) {
    const picked = String(props.selectedId) === String(area.id)
    const start = overlays.length
    const drawn = drawBoundary(geometryOf(area.boundary), {
      fillColor: picked ? '#b04434' : '#4d8b5b',
      fillOpacity: picked ? 0.22 : 0.14,
      strokeColor: picked ? '#a33128' : '#2f6b4e',
      strokeWeight: picked ? 3 : 2,
      strokeOpacity: 0.9,
      zIndex: picked ? 60 : 40
    }, () => emit('select', area))
    if (drawn) fitTargets.push(...overlays.slice(start))
  }

  // 分区：虚线，只在作业区内部
  for (const subarea of props.subareas) {
    const start = overlays.length
    const drawn = drawBoundary(geometryOf(subarea.boundary), {
      fillColor: '#d9a441',
      fillOpacity: 0.08,
      strokeColor: '#b98428',
      strokeWeight: 2,
      strokeStyle: 'dashed',
      zIndex: 35
    })
    if (drawn) fitTargets.push(...overlays.slice(start))
  }

  // 中心点标记
  for (const area of props.areas) {
    if (area.longitude == null || area.latitude == null) continue
    const picked = String(props.selectedId) === String(area.id)
    const marker = new AMap.Marker({
      position: toGcj([area.longitude, area.latitude]),
      title: area.name,
      anchor: 'center',
      zIndex: picked ? 120 : 100,
      content: `<span class="area-marker${picked ? ' is-picked' : ''}">${escapeHtml(area.name)}</span>`
    })
    marker.on('click', () => emit('select', area))
    overlays.push(marker)
  }

  if (overlays.length) map.add(overlays)
  if (fit && fitTargets.length) map.setFitView(fitTargets, false, [60, 60, 60, 60], 15)
  else if (fit && overlays.length) map.setFitView(overlays, false, [60, 60, 60, 60], 15)
}

onMounted(async () => {
  try {
    AMap = await loadAmap()
    map = new AMap.Map(el.value, {
      zoom: 12,
      viewMode: '2D',
      resizeEnable: true,
      mapStyle: 'amap://styles/whitesmoke'
    })
    map.addControl(new AMap.Scale())
    render(true)
  } catch (exception) {
    error.value = exception.message
  }
})

watch(() => [props.areas, props.subareas, props.selectedId], () => render(false), { deep: true })

onBeforeUnmount(() => {
  if (map) map.destroy()
  map = null
  overlays = []
})
</script>

<template>
  <div class="work-area-map-wrap">
    <div ref="el" class="work-area-map" :style="{ height }" aria-label="作业区分布地图"></div>
    <p v-if="error" class="error" role="alert">地图加载失败：{{ error }}</p>
    <div class="work-area-legend" aria-hidden="true">
      <span><i class="legend-area" />作业区边界</span>
      <span><i class="legend-subarea" />分区边界</span>
      <span><i class="legend-picked" />当前筛选</span>
    </div>
  </div>
</template>

<style>
/* AMap 会克隆标记节点，样式需要脱离 scoped。 */
.work-area-map {
  width: 100%;
  max-width: 900px;
  margin: 0 auto;
  border: 1px solid #dfe8e1;
  border-radius: 12px;
  overflow: hidden;
}
.area-marker {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  color: #2f5b43;
  background: rgba(255, 255, 255, .94);
  border: 1px solid #cfe0d4;
  border-radius: 999px;
  box-shadow: 0 3px 10px rgba(24, 57, 40, .16);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}
.area-marker::before {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #2f6b4e;
  content: "";
}
.area-marker.is-picked {
  color: #fff;
  background: #b04434;
  border-color: #b04434;
}
.area-marker.is-picked::before { background: #fff; }
.work-area-map-wrap { display: grid; gap: 8px; justify-items: center; }
.work-area-legend { display: flex; flex-wrap: wrap; gap: 16px; color: #6b7f72; font-size: 12px; }
.work-area-legend span { display: inline-flex; align-items: center; gap: 6px; }
.work-area-legend i { display: inline-block; width: 18px; height: 0; }
.work-area-legend .legend-area { border-top: 2px solid #2f6b4e; }
.work-area-legend .legend-subarea { border-top: 2px dashed #b98428; }
.work-area-legend .legend-picked { border-top: 3px solid #b04434; }
</style>
