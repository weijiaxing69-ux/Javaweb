<script setup>
import { nextTick, onMounted, onUnmounted, watch, ref } from 'vue'
import { parseGeometry, wgs84ToGcj02 } from '../../utils/coordinates.js'
import { loadAmap } from '../../integrations/amap.js'

const props = defineProps({ areas: { type: Array, default: () => [] } })
const emit = defineEmits(['select'])
const host = ref(null), error = ref('')
let AMap, map, overlays = []
function render(){if(!map||!AMap)return;if(overlays.length)map.remove(overlays);overlays=[];const bounds=[]
  for(const area of props.areas){const geometry=parseGeometry(area.boundaryJson);const ring=geometry?.type==='Polygon'?geometry.coordinates?.[0]?.slice(0,-1):[];if(!ring?.length)continue;const path=ring.map(wgs84ToGcj02);const polygon=new AMap.Polygon({path,strokeColor:area.status==='ACTIVE'?'#34784b':'#929b93',strokeWeight:2,fillColor:area.status==='ACTIVE'?'#8eb775':'#a9afa9',fillOpacity:.2});polygon.on('click',()=>emit('select',area));map.add(polygon);overlays.push(polygon);bounds.push(...path);const marker=new AMap.Marker({position:wgs84ToGcj02([area.centerLongitude,area.centerLatitude]),title:area.name,label:{content:area.name,direction:'top'}});marker.on('click',()=>emit('select',area));map.add(marker);overlays.push(marker);bounds.push(wgs84ToGcj02([area.centerLongitude,area.centerLatitude]))}
  if(bounds.length)map.setFitView(overlays,false,[36,36,36,36])
}
watch(()=>props.areas,render,{deep:true})
onMounted(async()=>{try{await nextTick();AMap=await loadAmap();map=new AMap.Map(host.value,{zoom:12,center:wgs84ToGcj02([116.35,40.01]),viewMode:'2D',resizeEnable:true});map.addControl(new AMap.Scale());map.addControl(new AMap.ToolBar({position:'RT'}));render()}catch(e){error.value=e.message||'地图加载失败。'}})
onUnmounted(()=>{map?.destroy();map=null})
</script>

<template><div class="work-area-directory-map"><div ref="host" class="directory-map-host"></div><p v-if="error" class="map-error">{{ error }}</p><p v-else class="map-caption">点击区域查看或编辑。底图 GCJ-02，作业区边界按 WGS84 保存。</p></div></template>
