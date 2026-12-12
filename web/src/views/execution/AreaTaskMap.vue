<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { parseGeometry, wgs84ToGcj02 } from '../../utils/coordinates.js'
import { loadAmap } from '../../integrations/amap.js'

const props = defineProps({
  workAreaBoundary: { type: Object, default: null },
  scopeBoundary: { type: Object, default: null },
  taskBoundary: { type: Object, default: null },
  surveyArea: { type: Object, default: null },
  takeoffPoint: { type: Object, default: null },
  landingPoint: { type: Object, default: null },
  sites: { type: Array, default: () => [] },
  actualPositions: { type: Array, default: () => [] },
  taskLabel: { type: String, default: '' }
})

const host = ref(null)
const error = ref('')
let AMap
let map
let overlays = []
const showSubarea = computed(() => Boolean(props.scopeBoundary && JSON.stringify(props.scopeBoundary) !== JSON.stringify(props.workAreaBoundary)))
const showTaskBoundary = computed(() => Boolean(props.taskBoundary
  && JSON.stringify(props.taskBoundary) !== JSON.stringify(props.scopeBoundary)
  && JSON.stringify(props.taskBoundary) !== JSON.stringify(props.workAreaBoundary)))
const showDronePlan = computed(() => Boolean(props.surveyArea || props.takeoffPoint || props.landingPoint))

function polygonRings(geometry) {
  const value = parseGeometry(geometry)
  if (value?.type === 'Polygon') return (value.coordinates || []).slice(0, 1)
  if (value?.type === 'MultiPolygon') return (value.coordinates || []).map(polygon => polygon?.[0]).filter(Boolean)
  return []
}

function sameGeometry(left, right) {
  return Boolean(left && right && JSON.stringify(left) === JSON.stringify(right))
}

function addPolygon(geometry, style) {
  for (const ring of polygonRings(geometry)) {
    const path = ring.filter(point => Array.isArray(point) && point.length >= 2).map(wgs84ToGcj02)
    if (path.length < 4) continue
    const polygon = new AMap.Polygon({ path, ...style })
    map.add(polygon)
    overlays.push(polygon)
  }
}

function addPlanMarker(geometry, label, color) {
  const value = parseGeometry(geometry)
  if (value?.type !== 'Point' || !Array.isArray(value.coordinates)) return
  const point = wgs84ToGcj02(value.coordinates)
  const marker = new AMap.Marker({
    position: point,
    title: label,
    label: { content: label, direction: 'top', offset: new AMap.Pixel(0, -4) },
    anchor: 'bottom-center',
    content: `<span style="display:block;width:14px;height:14px;border:3px solid #fff;border-radius:50%;background:${color};box-shadow:0 1px 6px #193f2d88"></span>`,
    offset: new AMap.Pixel(-10, -10),
    zIndex: 150
  })
  map.add(marker)
  overlays.push(marker)
}

function addActualMarker(position, corrected, bounds) {
  const longitude = corrected ? position.correctedLongitude : position.longitude
  const latitude = corrected ? position.correctedLatitude : position.latitude
  if (longitude == null || latitude == null) return
  const point = wgs84ToGcj02([Number(longitude), Number(latitude)])
  const sourceLabel = ({ GPS: 'GPS实测', SYSTEM: '系统定位', MAP: '地图选点', MANUAL: '手工输入', TEST: '测试模拟' })[position.source] || '定位记录'
  const label = corrected ? `人工修正 ${position.code || ''}` : `${sourceLabel} ${position.code || ''}`
  const marker = new AMap.Marker({
    position: point,
    title: label,
    label: { content: label, direction: 'bottom', offset: new AMap.Pixel(0, 5) },
    anchor: 'center',
    content: corrected
      ? '<span style="display:block;width:12px;height:12px;border:2px solid #fff;background:#d66a45;transform:rotate(45deg);box-shadow:0 1px 5px #193f2d88"></span>'
      : '<span style="display:block;width:16px;height:16px;border:3px solid #fff;border-radius:50%;background:#e79a36;box-shadow:0 1px 6px #193f2d88"></span>',
    offset: corrected ? new AMap.Pixel(-7, -7) : new AMap.Pixel(-9, -9),
    zIndex: corrected ? 190 : 180
  })
  map.add(marker)
  overlays.push(marker)
  bounds.push(point)
}

function render() {
  if (!map || !AMap) return
  if (overlays.length) map.remove(overlays)
  overlays = []
  const bounds = []

  if (props.workAreaBoundary) {
    addPolygon(props.workAreaBoundary, { strokeColor: '#75867a', strokeWeight: 2, strokeStyle: 'dashed', fillColor: '#c9d6c9', fillOpacity: 0.08 })
  }
  if (props.scopeBoundary && !sameGeometry(props.scopeBoundary, props.workAreaBoundary)) {
    addPolygon(props.scopeBoundary, { strokeColor: '#786ba8', strokeWeight: 2, strokeStyle: 'dashed', fillColor: '#9388be', fillOpacity: 0.18 })
  }
  if (props.taskBoundary && !sameGeometry(props.taskBoundary, props.scopeBoundary) && !sameGeometry(props.taskBoundary, props.workAreaBoundary)) {
    addPolygon(props.taskBoundary, { strokeColor: '#34774d', strokeWeight: 3, fillColor: '#7fb58a', fillOpacity: 0.22 })
  }
  if (props.surveyArea) addPolygon(props.surveyArea, { strokeColor: '#bd8145', strokeWeight: 3, fillColor: '#e8b96c', fillOpacity: 0.24 })
  addPlanMarker(props.takeoffPoint, '起飞点', '#3274b9')
  addPlanMarker(props.landingPoint, '降落点', '#bd624d')

  for (const position of props.actualPositions) {
    addActualMarker(position, false, bounds)
    if (position.correctedLongitude != null && position.correctedLatitude != null) {
      addActualMarker(position, true, bounds)
    }
  }

  for (const site of props.sites) {
    const geometry = parseGeometry(site.geometry || site.geometryText)
    if (!geometry) continue
    if (geometry.type === 'Point') {
      const point = wgs84ToGcj02(geometry.coordinates)
      const marker = new AMap.Marker({
        position: point,
        title: `${site.code || ''} ${site.name || ''}`.trim(),
        label: { content: site.code || site.name || '计划点', direction: 'top' },
        anchor: 'bottom-center',
        zIndex: 120
      })
      map.add(marker)
      overlays.push(marker)
      bounds.push(point)
    } else if (geometry.type === 'LineString') {
      const path = (geometry.coordinates || []).map(wgs84ToGcj02)
      if (path.length >= 2) {
        const line = new AMap.Polyline({ path, strokeColor: '#3568b3', strokeWeight: 4, strokeOpacity: 0.88, lineJoin: 'round' })
        map.add(line)
        overlays.push(line)
        bounds.push(...path)
      }
    }
  }

  for (const geometry of [props.workAreaBoundary, props.scopeBoundary, props.taskBoundary, props.surveyArea]) {
    polygonRings(geometry).forEach(ring => bounds.push(...ring.map(wgs84ToGcj02)))
  }
  for (const geometry of [props.takeoffPoint, props.landingPoint]) {
    const value = parseGeometry(geometry)
    if (value?.type === 'Point' && Array.isArray(value.coordinates)) bounds.push(wgs84ToGcj02(value.coordinates))
  }
  if (overlays.length) map.setFitView(overlays, false, [36, 36, 36, 36])
  else if (bounds.length) map.setFitView([], false, [36, 36, 36, 36])
}

watch(() => [props.workAreaBoundary, props.scopeBoundary, props.taskBoundary, props.surveyArea, props.takeoffPoint, props.landingPoint, props.sites, props.actualPositions], render, { deep: true })

onMounted(async () => {
  if (!key || !security) {
    error.value = '请配置高德地图 JSAPI Key 与安全密钥。'
    return
  }
  try {
    await nextTick()
    AMap = await loadAmap()
    map = new AMap.Map(host.value, { zoom: 14, center: wgs84ToGcj02([116.35, 40.01]), viewMode: '2D', resizeEnable: true })
    map.addControl(new AMap.Scale())
    map.addControl(new AMap.ToolBar({ position: 'RT' }))
    render()
  } catch (cause) {
    error.value = cause.message || '地图加载失败。'
  }
})

onUnmounted(() => {
  map?.destroy()
  map = null
})
</script>

<template>
  <section class="area-task-map-card">
    <header><div><span class="eyebrow">空间关系 · WGS84</span><h2>{{ taskLabel || '作业区空间范围' }}</h2></div><span v-if="sites.length" class="map-count">{{ sites.length }} 个计划项</span></header>
    <div ref="host" class="area-task-map-host"><p v-if="error" class="map-error">{{ error }}</p></div>
    <p class="map-caption">灰色虚线为完整作业区，紫色虚线为所选分区，绿色实线为任务边界；橙色圆点为原始GPS实测位置，橙色菱形为人工修正位置。底图 GCJ-02，业务坐标按 WGS84 保存。</p>
    <div class="area-task-map-legend"><span><i class="area-key" />完整作业区</span><span v-if="showSubarea"><i class="subarea-key" />作业分区</span><span v-if="showTaskBoundary"><i class="task-key" />任务边界</span><span v-if="showDronePlan"><i class="survey-key" />无人机普查区</span><span v-if="sites.length"><i class="plan-key" />计划点/路线</span><span v-if="takeoffPoint || landingPoint"><i class="flight-key" />起飞/降落点</span><span v-if="actualPositions.length"><i class="actual-key" />GPS实测</span><span v-if="actualPositions.some(item => item.correctedLongitude != null)"><i class="corrected-key" />人工修正</span></div>
  </section>
</template>

<style scoped>
.area-task-map-card{display:grid;gap:12px;min-width:0;padding:17px;border:1px solid #e3eae2;border-radius:13px;background:#fff}.area-task-map-card header{display:flex;justify-content:space-between;align-items:center;gap:12px}.area-task-map-card h2{margin:4px 0 0;color:#2d4936;font-size:16px}.map-count{padding:6px 9px;border-radius:8px;background:#edf4ee;color:#477354;font-size:10px}.area-task-map-host{position:relative;min-height:390px;overflow:hidden;border:1px solid #e1e8e1;border-radius:10px;background:#f1f5f0}.map-error{position:absolute;inset:0;display:grid;place-content:center;margin:0;padding:20px;background:#fff4f1;color:#9d463c;font-size:12px;text-align:center}.map-caption{margin:0;color:#78877c;font-size:10px;line-height:1.6}.area-task-map-legend{display:flex;flex-wrap:wrap;gap:12px;color:#65776a;font-size:10px}.area-task-map-legend span{display:flex;align-items:center;gap:6px}.area-task-map-legend i{width:12px;height:12px;border-radius:3px}.area-key{border:2px dashed #75867a;background:#eef2ee}.subarea-key{border:2px dashed #786ba8;background:#e7e2f3}.task-key{border:2px solid #34774d;background:#d7ebdb}.plan-key{background:#3568b3}@media(max-width:760px){.area-task-map-host{min-height:300px}}
.survey-key{border:2px solid #bd8145;background:#f6dfbb}.flight-key{border-radius:50%!important;background:#3274b9}
.actual-key{border:3px solid #e79a36;border-radius:50%!important;background:#fff}.corrected-key{border:2px solid #d66a45;background:#d66a45;transform:rotate(45deg)}
</style>
