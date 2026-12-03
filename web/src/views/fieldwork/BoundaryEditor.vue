<script setup>
import { computed, ref, watch } from 'vue'
const props=defineProps({modelValue:Object,readonly:Boolean,longitude:[Number,String],latitude:[Number,String],parent:Object})
const emit=defineEmits(['update:modelValue','center'])
const svg=ref(null),drawing=ref(false),points=ref([]),zoom=ref(1),drag=ref(-1),error=ref(''),radius=ref(200),mode=ref('polygon')
const saved=ref(null),dragExtent=ref(null)
const ring=computed(()=>props.modelValue?.type==='Polygon'?props.modelValue.coordinates[0]:[])
const numeric=(value,fallback)=>value!==''&&value!=null&&Number.isFinite(Number(value))?Number(value):fallback
const center=computed(()=>[numeric(props.longitude,116.35),numeric(props.latitude,40.01)])
const extent=computed(()=>{
  if(dragExtent.value)return dragExtent.value
  const all=[center.value,...ring.value,...(props.parent?.type==='Polygon'?props.parent.coordinates[0]:[])]
  if(props.parent?.type==='Point')all.push(props.parent.coordinates)
  if(props.modelValue?.type==='Point') all.push(props.modelValue.coordinates)
  let x=center.value[0],y=center.value[1],span=.008
  if(all.length){const xs=all.map(p=>p[0]),ys=all.map(p=>p[1]);x=(Math.min(...xs)+Math.max(...xs))/2;y=(Math.min(...ys)+Math.max(...ys))/2;span=Math.max(Math.max(...xs)-Math.min(...xs),(Math.max(...ys)-Math.min(...ys))/.6,.002)*1.5}
  if(props.modelValue?.type==='Point')span=Math.max(span,props.modelValue.radiusMeters/111320*4)
  if(props.parent?.type==='Point')span=Math.max(span,props.parent.radiusMeters/111320*4)
  span/=zoom.value;return [x-span/2,y-span*.3,x+span/2,y+span*.3]
})
const xy=p=>[(p[0]-extent.value[0])/(extent.value[2]-extent.value[0])*1000,600-(p[1]-extent.value[1])/(extent.value[3]-extent.value[1])*600]
const path=p=>p.map(x=>xy(x).join(',')).join(' ')
function coord(e){const box=svg.value.getBoundingClientRect(),px=(e.clientX-box.left)/box.width,py=(e.clientY-box.top)/box.height;return [+(extent.value[0]+px*(extent.value[2]-extent.value[0])).toFixed(7),+(extent.value[3]-py*(extent.value[3]-extent.value[1])).toFixed(7)]}
function click(e){if(props.readonly||drag.value>=0)return;if(drawing.value)points.value.push(coord(e));else emit('center',coord(e))}
function start(){saved.value=props.modelValue?JSON.parse(JSON.stringify(props.modelValue)):null;points.value=[];drawing.value=true;error.value='';mode.value='polygon'}
function startRectangle(){start();mode.value='rectangle'}
function finish(){if(mode.value==='rectangle'){if(points.value.length!==2){error.value='矩形请依次选择两个对角点';return}const [a,b]=points.value;emit('update:modelValue',{type:'Polygon',coordinates:[[a,[b[0],a[1]],b,[a[0],b[1]],a]]})}else{if(points.value.length<3){error.value='至少绘制三个顶点';return}emit('update:modelValue',{type:'Polygon',coordinates:[[...points.value,points.value[0]]]})}drawing.value=false}
function move(e){if(drag.value<0||props.readonly)return;const updated=ring.value.map(p=>[...p]);updated[drag.value]=coord(e);if(drag.value===0)updated[updated.length-1]=updated[0];emit('update:modelValue',{type:'Polygon',coordinates:[updated]})}
function end(){drag.value=-1;dragExtent.value=null}
function beginDrag(e,index){if(!props.readonly){dragExtent.value=[...extent.value];drag.value=index;e.target.setPointerCapture(e.pointerId)}}
function circle(){if(radius.value<=0){error.value='半径须大于0';return}emit('update:modelValue',{type:'Point',coordinates:center.value,radiusMeters:Number(radius.value)});drawing.value=false}
const raw=ref('')
watch(()=>props.modelValue,v=>raw.value=JSON.stringify(v||{},null,2),{deep:true,immediate:true})
function apply(){try{const v=JSON.parse(raw.value);if(!['Polygon','Point'].includes(v.type))throw Error();emit('update:modelValue',v);error.value=''}catch{error.value='请输入合法GeoJSON Polygon，或带radiusMeters的Point'}}
</script>
<template><div class="boundary-editor"><p class="hint">WGS84 经纬度地图 · 点击设置中心；绘制时点击添加顶点，拖动顶点可调整。测试位置请在资料中注明。</p>
<div class="toolbar"><button type="button" @click="zoom=Math.min(16,zoom*1.5)">放大</button><button type="button" @click="zoom=Math.max(.125,zoom/1.5)">缩小</button><button type="button" @click="zoom=1">适合范围</button><template v-if="!readonly"><button type="button" @click="start">重绘多边形</button><button type="button" @click="startRectangle">绘制矩形（选两个对角点）</button><button v-if="drawing" type="button" @click="finish">闭合并确认</button><button v-if="drawing" type="button" @click="drawing=false;points=[];emit('update:modelValue',saved)">取消绘制</button></template></div>
<svg ref="svg" viewBox="0 0 1000 600" preserveAspectRatio="none" class="coordinate-map" aria-label="作业区经纬度边界地图" @click="click" @pointermove="move" @pointerup="end" @pointercancel="end" @pointerleave="end">
<defs><pattern id="fw-grid" width="100" height="100" patternUnits="userSpaceOnUse"><path d="M 100 0 L 0 0 0 100" fill="none" stroke="#c2d5cd" stroke-width="1" /></pattern></defs><rect width="1000" height="600" fill="#edf4ee"/><rect width="1000" height="600" fill="url(#fw-grid)"/>
<polygon v-if="parent?.type==='Polygon'" :points="path(parent.coordinates[0])" fill="#dce9df" stroke="#778d80" stroke-width="3" stroke-dasharray="10 5"/>
<ellipse v-if="parent?.type==='Point'" :cx="xy(parent.coordinates)[0]" :cy="xy(parent.coordinates)[1]" :rx="parent.radiusMeters/(111320*Math.cos(parent.coordinates[1]*Math.PI/180))/(extent[2]-extent[0])*1000" :ry="parent.radiusMeters/111320/(extent[3]-extent[1])*600" fill="#dce9df" stroke="#778d80" stroke-width="3" stroke-dasharray="10 5"/>
<polygon v-if="ring.length" :points="path(ring)" fill="#30755433" stroke="#276343" stroke-width="3"/>
<ellipse v-if="modelValue?.type==='Point'" :cx="xy(modelValue.coordinates)[0]" :cy="xy(modelValue.coordinates)[1]" :rx="modelValue.radiusMeters/(111320*Math.cos(modelValue.coordinates[1]*Math.PI/180))/(extent[2]-extent[0])*1000" :ry="modelValue.radiusMeters/111320/(extent[3]-extent[1])*600" fill="#30755433" stroke="#276343" stroke-width="3"/>
<polyline v-if="drawing" :points="path(points)" fill="none" stroke="#ad6923" stroke-width="3"/>
<circle v-for="(p,i) in ring.slice(0,-1)" :key="i" :cx="xy(p)[0]" :cy="xy(p)[1]" r="8" fill="#f2b85d" stroke="#704c1e" @click.stop @pointerdown.stop.prevent="e=>beginDrag(e,i)"/>
<circle :cx="xy(center)[0]" :cy="xy(center)[1]" r="6" fill="#b04434"/>
<text x="12" y="25" font-size="17" fill="#294637">北 ↑　{{ extent[3].toFixed(6) }}°N</text><text x="12" y="580" font-size="17">{{ extent[0].toFixed(6) }}°E</text><text x="750" y="580" font-size="17">{{ extent[2].toFixed(6) }}°E</text>
</svg><p class="hint">中心：{{ center[0] }}，{{ center[1] }} · 边界：{{ modelValue?.type || '尚未绘制' }}</p>
<template v-if="!readonly"><div class="toolbar"><label>圆形半径（米）<input type="number" min="1" max="1000000" v-model="radius" /></label><button type="button" @click="circle">以中心生成圆形</button><button type="button" @click="emit('update:modelValue',null)">清空边界</button></div><details><summary>经纬度手工编辑／导入GeoJSON</summary><textarea rows="8" v-model="raw" aria-label="GeoJSON边界"/><button type="button" @click="apply">应用坐标</button></details></template><p v-if="error" class="error" role="alert">{{ error }}</p></div></template>
