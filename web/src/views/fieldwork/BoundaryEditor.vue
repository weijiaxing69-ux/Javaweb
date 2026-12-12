<script setup>
/**
 * 作业区 / 分区边界编辑器。
 * 与任务计划页保持一致：统一使用高德底图，数据仍按 WGS84 保存。
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { loadAmap } from '../../integrations/amap.js'
import { gcj02ToWgs84, wgs84ToGcj02 } from '../../integrations/coordinates.js'

const props = defineProps({
  modelValue: { type: Object, default: null },
  readonly: { type: Boolean, default: false },
  longitude: { type: [Number, String], default: null },
  latitude: { type: [Number, String], default: null },
  parent: { type: Object, default: null }
})
const emit = defineEmits(['update:modelValue', 'center'])

const mapElement = ref(null)
const mapError = ref('')
const ready = ref(false)
const mode = ref('idle')        // idle | polygon | rectangle | circle
const draft = ref([])
const radius = ref(200)
const raw = ref('')
const rawError = ref('')

let AMap
let map
let overlays = []
// 拖动顶点会让中心随边界重算，此时不应再移动地图视野。
let suppressRecenter = false

const numeric = (value, fallback) => {
  const number = Number(value)
  return Number.isFinite(number) && value !== '' && value != null ? number : fallback
}
const center = computed(() => [numeric(props.longitude, 116.35), numeric(props.latitude, 40.01)])
const centerGcj = computed(() => wgs84ToGcj02(center.value))

const isCircle = geometry => geometry?.type === 'Point' && Array.isArray(geometry.coordinates)
const ring = geometry => geometry?.type === 'Polygon' ? (geometry.coordinates?.[0] ?? []) : []

watch(() => props.modelValue, value => { raw.value = JSON.stringify(value || {}, null, 2) }, { deep: true, immediate: true })

/** 由边界推算中心点：多边形用面积质心，圆形直接取圆心。 */
function centerOf(value) {
  if (!value) return null
  if (value.type === 'Point') return value.coordinates
  const ring = value.coordinates?.[0] ?? []
  if (ring.length < 3) return null
  const closed = ring.length > 1
    && ring[0][0] === ring[ring.length - 1][0]
    && ring[0][1] === ring[ring.length - 1][1]
  const points = closed ? ring.slice(0, -1) : ring
  let area = 0, cx = 0, cy = 0
  for (let index = 0; index < points.length; index += 1) {
    const [x1, y1] = points[index]
    const [x2, y2] = points[(index + 1) % points.length]
    const cross = x1 * y2 - x2 * y1
    area += cross
    cx += (x1 + x2) * cross
    cy += (y1 + y2) * cross
  }
  area /= 2
  if (Math.abs(area) < 1e-12) {
    const sum = points.reduce((acc, point) => [acc[0] + point[0], acc[1] + point[1]], [0, 0])
    return [Number((sum[0] / points.length).toFixed(7)), Number((sum[1] / points.length).toFixed(7))]
  }
  cx /= 6 * area
  cy /= 6 * area
  return [Number(cx.toFixed(7)), Number(cy.toFixed(7))]
}

/** 边界变更时同时更新边界和中心点，保证两者一致。 */
function applyBoundary(value) {
  emit('update:modelValue', value)
  const point = centerOf(value)
  if (point) emit('center', point)
}

function clearOverlays() {
  if (!map || !overlays.length) return
  map.remove(overlays)
  overlays = []
}

function addPolygon(geometry, style) {
  const points = ring(geometry)
  if (points.length < 3) return
  overlays.push(new AMap.Polygon({
    path: points.map(point => wgs84ToGcj02(point)),
    ...style
  }))
}

function addCircle(geometry, style) {
  overlays.push(new AMap.Circle({
    center: wgs84ToGcj02(geometry.coordinates),
    radius: Number(geometry.radiusMeters || 0),
    ...style
  }))
}

function addVertex(point, index) {
  const marker = new AMap.Marker({
    position: wgs84ToGcj02(point),
    anchor: 'center',
    draggable: !props.readonly,
    cursor: props.readonly ? 'default' : 'move',
    content: '<span class="be-vertex"></span>',
    zIndex: 120
  })
  marker.on('dragend', event => {
    const next = gcj02ToWgs84([event.lnglat.getLng(), event.lnglat.getLat()])
      .map(value => Number(value.toFixed(7)))
    const points = ring(props.modelValue).map(item => [...item])
    if (!points.length) return
    points[index] = next
    if (index === 0) points[points.length - 1] = next
    // 拖动顶点时不要因为中心重算而跳动地图视野。
    suppressRecenter = true
    applyBoundary({ type: 'Polygon', coordinates: [points] })
    setTimeout(() => { suppressRecenter = false }, 0)
  })
  overlays.push(marker)
}

function render(fit = false) {
  if (!map || !AMap) return
  clearOverlays()

  if (props.parent) {
    const parentStyle = { fillColor: '#dce9df', fillOpacity: 0.35, strokeColor: '#778d80', strokeWeight: 2, strokeStyle: 'dashed', zIndex: 30 }
    if (isCircle(props.parent)) addCircle(props.parent, parentStyle)
    else addPolygon(props.parent, parentStyle)
  }

  if (props.modelValue) {
    const style = { fillColor: '#307554', fillOpacity: 0.22, strokeColor: '#276343', strokeWeight: 3, zIndex: 50 }
    if (isCircle(props.modelValue)) addCircle(props.modelValue, style)
    else {
      addPolygon(props.modelValue, style)
      if (!props.readonly) ring(props.modelValue).slice(0, -1).forEach((point, index) => addVertex(point, index))
    }
  }

  // 中心点：未绘制边界时可拖动，用来把地图定位到目标位置。
  const centerMarker = new AMap.Marker({
    position: centerGcj.value,
    anchor: 'center',
    // 已绘制边界时中心由边界决定，不能再拖。
    draggable: !props.readonly && !props.modelValue,
    cursor: props.readonly || props.modelValue ? 'default' : 'move',
    content: '<span class="be-center"></span>',
    zIndex: 110
  })
  centerMarker.on('dragend', event => {
    const next = gcj02ToWgs84([event.lnglat.getLng(), event.lnglat.getLat()])
      .map(value => Number(value.toFixed(7)))
    emit('center', next)
  })
  overlays.push(centerMarker)

  if (draft.value.length) {
    const path = draft.value.map(point => wgs84ToGcj02(point))
    if (draft.value.length >= 3) {
      overlays.push(new AMap.Polygon({ path, fillColor: '#d48c30', fillOpacity: 0.18, strokeColor: '#c07a21', strokeWeight: 3, strokeStyle: 'dashed', zIndex: 90 }))
    } else if (path.length >= 2) {
      overlays.push(new AMap.Polyline({ path, strokeColor: '#c07a21', strokeWeight: 4, strokeStyle: 'dashed', zIndex: 90 }))
    }
    draft.value.forEach((point, index) => {
      overlays.push(new AMap.Marker({
        position: wgs84ToGcj02(point), anchor: 'center', zIndex: 100,
        content: `<span class="be-draft">${index + 1}</span>`
      }))
    })
  }

  map.add(overlays)
  if (fit && overlays.length) map.setFitView(overlays, false, [40, 40, 40, 40], 16)
}

function handleClick(event) {
  if (props.readonly || !mode.value) return
  const point = gcj02ToWgs84([event.lnglat.getLng(), event.lnglat.getLat()])
    .map(value => Number(value.toFixed(7)))

  if (mode.value === 'polygon') {
    draft.value = [...draft.value, point]
    render()
    return
  }
  if (mode.value === 'rectangle') {
    draft.value = [...draft.value, point]
    if (draft.value.length === 2) {
      const [a, b] = draft.value
      applyBoundary({ type: 'Polygon', coordinates: [[a, [b[0], a[1]], b, [a[0], b[1]], a]] })
      draft.value = []
      mode.value = 'idle'
    }
    render()
    return
  }
  // 未绘制边界时点击地图：设置中心点并把地图移到该位置，便于新建作业区时定位。
  // 已有边界后中心随边界计算，点击不再改中心。
  if (mode.value === 'idle' && !draft.value.length && !props.modelValue) {
    emit('center', point)
  }
}

function startPolygon() {
  draft.value = []
  mode.value = 'polygon'
  render()
}
function startRectangle() {
  draft.value = []
  mode.value = 'rectangle'
  render()
}
function finishDraft() {
  if (mode.value === 'polygon') {
    if (draft.value.length < 3) { mapError.value = '至少绘制三个顶点'; return }
    applyBoundary({ type: 'Polygon', coordinates: [[...draft.value, draft.value[0]]] })
  }
  draft.value = []
  mode.value = 'idle'
  mapError.value = ''
  render()
}
function cancelDraft() {
  draft.value = []
  mode.value = 'idle'
  mapError.value = ''
  render()
}
function applyCircle() {
  if (radius.value <= 0) { mapError.value = '半径须大于 0'; return }
  applyBoundary({ type: 'Point', coordinates: center.value, radiusMeters: Number(radius.value) })
  mapError.value = ''
}
function clearBoundary() {
  emit('update:modelValue', null)
}
function zoomBy(delta) {
  if (!map) return
  const level = map.getZoom()
  map.setZoom(Math.min(19, Math.max(3, level + delta)))
}
function fitView() {
  if (!map) return
  const list = overlays.filter(item => item instanceof AMap.Polygon || item instanceof AMap.Circle)
  if (list.length) map.setFitView(list, false, [40, 40, 40, 40], 16)
  else map.setZoomAndCenter(15, centerGcj.value)
}
function applyRaw() {
  rawError.value = ''
  try {
    const value = JSON.parse(raw.value)
    if (!['Polygon', 'Point'].includes(value.type)) throw new Error('类型必须是 Polygon 或 Point')
    applyBoundary(value)
  } catch (exception) {
    rawError.value = 'GeoJSON 格式不正确：' + exception.message
  }
}

onMounted(async () => {
  try {
    AMap = await loadAmap()
    map = new AMap.Map(mapElement.value, {
      zoom: 15,
      center: centerGcj.value,
      viewMode: '2D',
      resizeEnable: true
    })
    map.addControl(new AMap.Scale())
    map.addControl(new AMap.ToolBar({ position: { top: '10px', right: '10px' } }))
    map.on('click', handleClick)
    ready.value = true
    render(true)
  } catch (exception) {
    mapError.value = exception.message + '；可手工填写下方 GeoJSON 继续录入。'
  }
})

onBeforeUnmount(() => {
  if (map) map.destroy()
  map = null
  overlays = []
})

watch(() => [props.modelValue, props.parent, props.longitude, props.latitude], () => render(false), { deep: true })

// 中心点变化时同步地图视野：手动改经纬度、点地图、生成圆形都会跟随。
watch(centerGcj, value => {
  if (!map || suppressRecenter) return
  map.setCenter(value)
})
</script>

<template>
  <div class="be">
    <div class="be-toolbar">
      <button type="button" class="be-btn" @click="zoomBy(1)">放大</button>
      <button type="button" class="be-btn" @click="zoomBy(-1)">缩小</button>
      <button type="button" class="be-btn" @click="fitView">适合范围</button>
      <template v-if="!readonly">
        <button type="button" class="be-btn" :class="{ active: mode === 'polygon' }" @click="startPolygon">绘制多边形</button>
        <button type="button" class="be-btn" :class="{ active: mode === 'rectangle' }" @click="startRectangle">绘制矩形</button>
        <button v-if="mode === 'polygon' || mode === 'rectangle'" type="button" class="be-btn primary" @click="finishDraft">闭合并确认</button>
        <button v-if="mode !== 'idle'" type="button" class="be-btn" @click="cancelDraft">取消绘制</button>
      </template>
    </div>

    <template v-if="!readonly">
      <div class="be-radius-block">
        <span class="be-label">圆形范围（以中心点生成）</span>
        <div class="be-radius-row">
          <label class="be-radius">半径（米）<input v-model.number="radius" type="number" min="1" max="1000000" /></label>
          <button type="button" class="be-btn" @click="applyCircle">以中心生成圆形</button>
          <button type="button" class="be-btn danger" @click="clearBoundary">清空边界</button>
        </div>
      </div>
    </template>

    <p class="be-hint">
      {{ readonly
        ? '高德底图 · 数据按 WGS84 保存，当前为只读查看。'
        : '高德底图 · 数据按 WGS84 保存。未绘制边界时可点击地图或拖动红点设置中心；绘制后中心随边界自动计算。' }}
    </p>

    <div ref="mapElement" class="be-map" :class="{ readonly }" aria-label="作业区经纬度边界地图"></div>

    <p v-if="mapError" class="be-error" role="alert">{{ mapError }}</p>

    <p class="be-hint">中心：{{ center[0] }}，{{ center[1] }} · 边界：{{ modelValue?.type === 'Point' ? '圆形' : modelValue?.type === 'Polygon' ? '多边形' : '尚未绘制' }}</p>

    <template v-if="!readonly">
      <details class="be-raw">
        <summary>经纬度手工编辑／导入 GeoJSON</summary>
        <textarea v-model="raw" rows="8" aria-label="GeoJSON 边界" />
        <button type="button" class="be-btn" @click="applyRaw">应用坐标</button>
        <p v-if="rawError" class="be-error" role="alert">{{ rawError }}</p>
      </details>
    </template>
  </div>
</template>

<style scoped>
.be { display: grid; gap: 10px; }
.be-toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.be-btn {
  padding: 7px 13px;
  color: #2c4f3b;
  background: #fff;
  border: 1px solid #c9dacf;
  border-radius: 8px;
  font: inherit;
  font-size: 12.5px;
}
.be-btn:hover { background: #f1f7f2; }
.be-btn.active, .be-btn.primary { color: #fff; background: #2f6b4e; border-color: #2f6b4e; }
.be-btn.danger { color: #9a3d35; border-color: #e6c8c2; background: #fdf4f2; }
.be-hint { margin: 0; color: #6b7f72; font-size: 12.5px; }
.be-error { margin: 0; color: #8b332e; font-size: 12.5px; }
.be-map { width: 100%; height: 380px; border: 1px solid #c9dacf; border-radius: 12px; overflow: hidden; }
.be-map.readonly { height: 300px; }
.be-radius-block { display: grid; gap: 7px; padding: 11px 13px; background: #f7faf7; border: 1px solid #e0ebe2; border-radius: 10px; }
.be-label { color: #3d5a49; font-size: 12.5px; font-weight: 650; }
.be-radius-row { display: flex; flex-wrap: wrap; align-items: flex-end; gap: 8px; }
.be-radius { display: grid; gap: 5px; color: #5c7364; font-size: 12px; }
.be-radius input { width: 130px; padding: 7px 9px; border: 1px solid #c9dacf; border-radius: 7px; font: inherit; }
.be-raw summary { color: #3d5a49; font-size: 12.5px; cursor: pointer; }
.be-raw textarea { width: 100%; margin-top: 8px; font-family: ui-monospace, Consolas, monospace; font-size: 12px; }
</style>

<style>
/* 地图覆盖物样式需要脱离 scoped，AMap 会克隆节点。 */
.be-vertex {
  display: block;
  width: 14px; height: 14px;
  background: #f2b85d;
  border: 2px solid #704c1e;
  border-radius: 50%;
  box-shadow: 0 1px 4px rgba(0, 0, 0, .25);
}
.be-center {
  display: block;
  width: 12px; height: 12px;
  background: #b04434;
  border: 2px solid #fff;
  border-radius: 50%;
  box-shadow: 0 0 0 2px rgba(176, 68, 52, .35);
}
.be-draft {
  display: grid;
  width: 20px; height: 20px;
  place-items: center;
  background: #d48c30;
  border: 2px solid #fff;
  border-radius: 50%;
  color: #fff;
  font-size: 11px;
  font-weight: 700;
}
</style>
