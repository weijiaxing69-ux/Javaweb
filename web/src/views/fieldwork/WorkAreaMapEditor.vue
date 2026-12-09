<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { gcj02ToWgs84, wgs84ToGcj02 } from '../../utils/coordinates.js'
import { loadAmap } from '../../integrations/amap.js'

const props = defineProps({ center: Array, boundary: Object, shapeType: String, radiusM: [Number, String] })
const emit = defineEmits(['update:center', 'update:boundary', 'update:shapeType', 'update:radiusM', 'source-change'])
const mapHost = ref(null), ready = ref(false), error = ref(''), mode = ref(''), message = ref('选择工具后点击地图；高德底图为 GCJ-02，数据以 WGS84 保存。'), draft = ref([])
const canFinish = computed(() => mode.value === 'POLYGON' && draft.value.length >= 3)
let AMap, map, overlays = [], clickHandler, firstCorner = null
const toMap = p => wgs84ToGcj02(p).map(Number)
function emitCenter(point) { emit('update:center', point.map(v => Number(Number(v).toFixed(7)))); emit('source-change','MAP') }
function circle(center, radius) {
  const pts=[], lat=center[1]*Math.PI/180, d=Number(radius)/6371008.8
  for(let i=0;i<48;i++){const b=2*Math.PI*i/48, y=Math.asin(Math.sin(lat)*Math.cos(d)+Math.cos(lat)*Math.sin(d)*Math.cos(b)), x=center[0]*Math.PI/180+Math.atan2(Math.sin(b)*Math.sin(d)*Math.cos(lat),Math.cos(d)-Math.sin(lat)*Math.sin(y));pts.push([x*180/Math.PI,y*180/Math.PI])}
  pts.push([...pts[0]]); return {type:'Polygon',coordinates:[pts]}
}
function ring(){return props.boundary?.type==='Polygon'?(props.boundary.coordinates?.[0]||[]).slice(0,-1).map(p=>p.map(Number)):[]}
function clear(){if(map&&overlays.length)map.remove(overlays);overlays=[]}
function addMarker(point,title,content,onDrag){const m=new AMap.Marker({position:toMap(point),draggable:true,anchor:'center',title,content});m.on('dragend',e=>onDrag(gcj02ToWgs84([e.lnglat.getLng(),e.lnglat.getLat()])));map.add(m);overlays.push(m)}
function render(){
  if(!map||!AMap)return;clear();const center=(props.center||[]).map(Number)
  if(center.length===2&&center.every(Number.isFinite)){addMarker(center,'作业区中心','<span class="area-center-pin"></span>',p=>emitCenter(p));map.setCenter(toMap(center))}
  const pts=props.shapeType==='CIRCLE'&&center.length===2?circle(center,Number(props.radiusM)||500).coordinates[0].slice(0,-1):ring()
  if(pts.length>=3){const poly=new AMap.Polygon({path:pts.map(toMap),strokeColor:'#2d7148',strokeWeight:3,fillColor:'#8eb775',fillOpacity:.24});map.add(poly);overlays.push(poly)
    if(props.shapeType!=='CIRCLE')pts.forEach((p,i)=>addMarker(p,`边界顶点 ${i+1}`,`<span class="area-vertex-pin">${i+1}</span>`,next=>{const updated=ring();updated[i]=next;setBoundary(updated)}))
    map.setFitView(overlays,false,[42,42,42,42])}
}
function setBoundary(points){if(points.length<3)return;emit('update:boundary',{type:'Polygon',coordinates:[[...points.map(p=>p.map(Number)),points[0].map(Number)]]});draft.value=[];render()}
function choose(next){mode.value=next;draft.value=[];firstCorner=null;message.value=({CENTER:'点击地图设置中心点。',RECTANGLE:'依次点击矩形的两个对角点。',CIRCLE:'点击圆心；半径可手工调整。',POLYGON:'逐点绘制多边形，至少三个点后完成。'})[next]}
function onMapClick(e){if(!mode.value)return;const p=gcj02ToWgs84([e.lnglat.getLng(),e.lnglat.getLat()])
  if(mode.value==='CENTER'){emitCenter(p);mode.value='';message.value='中心点已设置。';return}
  if(mode.value==='CIRCLE'){emit('update:shapeType','CIRCLE');emitCenter(p);emit('update:boundary',circle(p,Number(props.radiusM)||500));mode.value='';message.value='圆形已生成，可拖动中心点或改半径。';return}
  if(mode.value==='RECTANGLE'){if(!firstCorner){firstCorner=p;message.value='已选第一个角点，再选对角点。';return};const w=Math.min(firstCorner[0],p[0]),x=Math.max(firstCorner[0],p[0]),s=Math.min(firstCorner[1],p[1]),n=Math.max(firstCorner[1],p[1]);emit('update:shapeType','RECTANGLE');emitCenter([(w+x)/2,(s+n)/2]);setBoundary([[w,s],[x,s],[x,n],[w,n]]);mode.value='';message.value='矩形已生成，可拖动顶点调整。';return}
  draft.value=[...draft.value,p];message.value=`已添加 ${draft.value.length} 个顶点。`;clear();const line=new AMap.Polyline({path:draft.value.map(toMap),strokeColor:'#2d7148',strokeWeight:3,strokeStyle:'dashed'});map.add(line);overlays.push(line)
}
function finish(){if(!canFinish.value)return;emit('update:shapeType','POLYGON');setBoundary(draft.value);mode.value='';message.value='多边形边界已闭合，可拖动顶点调整。'}
function reset(){emit('update:boundary',null);draft.value=[];firstCorner=null;mode.value='';message.value='边界已清除，请重新绘制。';render()}
function radiusChanged(e){const r=Math.max(1,Math.min(100000,Number(e.target.value)||1));emit('update:radiusM',r);if(props.center?.length===2)emit('update:boundary',circle(props.center,r))}
watch(()=>[props.center,props.boundary,props.shapeType,props.radiusM],render,{deep:true})
onMounted(async()=>{try{await nextTick();AMap=await loadAmap();const center=(props.center||[116.35,40.01]).map(Number);map=new AMap.Map(mapHost.value,{zoom:14,center:toMap(center),viewMode:'2D',resizeEnable:true});map.addControl(new AMap.Scale());map.addControl(new AMap.ToolBar({position:'RT'}));clickHandler=onMapClick;map.on('click',clickHandler);ready.value=true;render()}catch(e){error.value=e.message||'地图加载失败。'}})
onUnmounted(()=>{if(map&&clickHandler)map.off('click',clickHandler);map?.destroy();map=null})
</script>

<template>
  <section class="work-area-map-editor">
    <div class="map-tools"><button type="button" :class="{active:mode==='CENTER'}" @click="choose('CENTER')">地图取中心</button><button type="button" :class="{active:mode==='RECTANGLE'}" @click="choose('RECTANGLE')">画矩形</button><button type="button" :class="{active:mode==='CIRCLE'}" @click="choose('CIRCLE')">画圆形</button><button type="button" :class="{active:mode==='POLYGON'}" @click="choose('POLYGON')">画多边形</button><button v-if="canFinish" class="finish" type="button" @click="finish">完成多边形</button><button class="reset" type="button" @click="reset">清除边界</button></div>
    <label v-if="shapeType==='CIRCLE'" class="radius-field">圆形半径（米）<input :value="radiusM" type="number" min="1" max="100000" @change="radiusChanged" /></label>
    <div ref="mapHost" class="map-host"></div><p v-if="error" class="map-error">{{ error }}</p><p v-else class="map-notice">{{ ready?message:'正在加载地图…' }}</p><p class="map-caption">浅绿色为作业区边界。中心点和边界顶点可拖动；地图选点与经纬度输入同步。</p>
  </section>
</template>
