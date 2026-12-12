<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { gcj02ToWgs84, parseGeometry, wgs84ToGcj02, validWgs84 } from '../../utils/coordinates.js'
import { loadAmap } from '../../integrations/amap.js'

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  planSites: { type: Array, default: () => [] },
  selectedSiteId: { type: String, default: '' },
  focusPoint: { type: Array, default: null }
})
const emit = defineEmits(['update:modelValue', 'select-site'])
const host = ref(null), error = ref(''), ready = ref(false)
let AMap, map, marker, clickHandler
let planOverlays = []
let resizeObserver

function coordinate(value) {
  if (!Array.isArray(value) || value.length < 2 || value.some(item => String(item).trim() === '')) return null
  const point = value.slice(0, 2).map(Number)
  return validWgs84(point[0], point[1]) ? point : null
}

function currentPoint() { return coordinate(props.modelValue) }
function focusPoint() {
  const fromProp = coordinate(props.focusPoint)
  if (fromProp) return fromProp
  const selected = props.planSites.find(site => site.siteId === props.selectedSiteId)
  const geometry = parseGeometry(selected?.geometry)
  return geometry?.type === 'Point' ? coordinate(geometry.coordinates) : null
}

// The ordinary AMap JS key serves mainland basemaps; overseas maps need a separate AMap permission.
function isMainlandMapPoint(point) {
  return point && point[0] >= 72 && point[0] <= 138 && point[1] >= 17.5 && point[1] <= 55.9
}

const hasCurrentPoint = computed(() => Boolean(currentPoint()))
const currentOutsideMap = computed(() => hasCurrentPoint.value && !isMainlandMapPoint(currentPoint()))

function cameraPoint() {
  const current = currentPoint()
  const target = focusPoint()
  if (current && isMainlandMapPoint(current)) return current
  if (target) return target
  return current || [116.35, 40.01]
}

function setPoint(point) {
  const wgs = gcj02ToWgs84(point)
  emit('update:modelValue', wgs.map(value => Number(Number(value).toFixed(7))))
}

function renderCurrentMarker() {
  if (!map || !AMap) return
  const point = currentPoint()
  if (!point) {
    if (marker) map.remove(marker)
    marker = null
    return
  }
  const mapPoint = wgs84ToGcj02(point)
  if (!marker) {
    marker = new AMap.Marker({ position: mapPoint, draggable: true, title: '当前位置（可拖动修正）', anchor: 'bottom-center' })
    marker.on('dragend', event => setPoint([event.lnglat.getLng(), event.lnglat.getLat()]))
    map.add(marker)
  } else marker.setPosition(mapPoint)
}

function renderPlanSites() {
  if (!map || !AMap) return
  if (planOverlays.length) map.remove(planOverlays)
  planOverlays = []
  for (const site of props.planSites) {
    const geometry = parseGeometry(site.geometry)
    if (geometry?.type === 'Point') {
      const point = coordinate(geometry.coordinates)
      if (!point) continue
      const selected = site.siteId === props.selectedSiteId
      const siteMarker = new AMap.Marker({
        position: wgs84ToGcj02(point),
        title: `${site.code || ''} · ${site.name || ''}`,
        anchor: 'center',
        label: { content: String(site.code || '样点').replace(/[&<>"']/g, ''), direction: 'top' },
        zIndex: selected ? 120 : 100
      })
      siteMarker.on('click', () => emit('select-site', site.siteId))
      map.add(siteMarker)
      planOverlays.push(siteMarker)
      continue
    }
    if (geometry?.type === 'LineString') {
      const path = (geometry.coordinates || []).map(coordinate).filter(Boolean).map(wgs84ToGcj02)
      if (path.length < 2) continue
      const line = new AMap.Polyline({ path, strokeColor: '#7888b5', strokeWeight: 5, strokeOpacity: 0.8, lineJoin: 'round', lineCap: 'round', zIndex: 80 })
      line.on('click', () => emit('select-site', site.siteId))
      map.add(line)
      planOverlays.push(line)
    }
  }
}

function syncMap() {
  if (!map) return
  renderPlanSites()
  renderCurrentMarker()
  const current = currentPoint()
  const target = focusPoint()
  const center = current && isMainlandMapPoint(current) ? current : target || current
  if (center) map.setCenter(wgs84ToGcj02(center))
}

function centerOnCurrent() {
  const point = currentPoint()
  if (!point || !map) return
  map.setZoomAndCenter(15, wgs84ToGcj02(point))
}

function centerOnTarget() {
  const point = focusPoint()
  if (!point || !map) return
  map.setZoomAndCenter(16, wgs84ToGcj02(point))
}

onMounted(async () => {
  try {
    await nextTick()
    AMap = await loadAmap()
    map = new AMap.Map(host.value, { zoom: 15, center: wgs84ToGcj02(cameraPoint()), viewMode: '2D', resizeEnable: true })
    map.addControl(new AMap.Scale())
    clickHandler = event => setPoint([event.lnglat.getLng(), event.lnglat.getLat()])
    map.on('click', clickHandler)
    ready.value = true
    syncMap()
    // 页面列宽或窗口大小变化后让高德重新计算地图画布尺寸。
    if (window.ResizeObserver && host.value) {
      resizeObserver = new ResizeObserver(() => map?.resize())
      resizeObserver.observe(host.value)
    }
    requestAnimationFrame(() => map?.resize())
  } catch (cause) { error.value = cause.message || '地图加载失败。' }
})

watch(() => [props.modelValue, props.planSites, props.selectedSiteId, props.focusPoint], syncMap, { deep: true })
onUnmounted(() => { resizeObserver?.disconnect(); if (map && clickHandler) map.off('click', clickHandler); map?.destroy(); map = null })
</script>

<template>
  <section class="coordinate-picker">
    <div class="map-toolbar">
      <span>{{ ready ? '蓝色为当前位置 · 标记计划样点与样线' : '任务地图' }}</span>
      <div class="map-actions">
        <button v-if="hasCurrentPoint" type="button" @click="centerOnCurrent">当前位置</button>
        <button v-if="focusPoint()" type="button" @click="centerOnTarget">计划样点</button>
      </div>
    </div>
    <div ref="host" class="map-host"></div>
    <p v-if="error" class="map-error">{{ error }}</p>
    <p v-else-if="currentOutsideMap" class="map-warning">当前位置在当前高德底图覆盖区外，地图保留该坐标但不会显示该区域底图；可切回计划样点查看任务地图。</p>
    <p v-else class="map-caption">{{ ready ? '点击地图或拖动蓝色标记调整当前位置；可点击计划样点或样线切换核验目标。地图坐标会转换为 WGS84 保存。' : '正在加载地图…' }}</p>
  </section>
</template>

<style scoped>
.coordinate-picker{display:grid;gap:6px}.map-toolbar{display:flex;align-items:center;justify-content:space-between;gap:10px;color:#7b897f;font-size:10px}.map-actions{display:flex;gap:6px}.map-actions button{padding:5px 8px;border:1px solid #dce5dc;border-radius:7px;background:#fff;color:#456b51;font-size:10px}.map-actions button:hover{background:#f1f7f1}.map-host{width:100%;height:260px;overflow:hidden;border:1px solid #e1e8e1;border-radius:10px;background:#eef2ed}.map-caption,.map-error,.map-warning{margin:0;color:#849087;font-size:10px;line-height:1.5}.map-error{color:#a44b40}.map-warning{padding:8px 10px;border-radius:7px;background:#fff5e7;color:#8a6021}
</style>
