<script setup>
import {computed} from 'vue'
const props=defineProps({modelValue:String}),emit=defineEmits(['update:modelValue'])
const date=computed(()=>props.modelValue?.slice(0,10)||''),time=computed(()=>props.modelValue?.slice(11,16)||'')
function changeDate(e){emit('update:modelValue',e.detail.value+'T'+(time.value||'08:00')+':00+08:00')}
function changeTime(e){const day=date.value||new Date(Date.now()+8*3600000).toISOString().slice(0,10);emit('update:modelValue',day+'T'+e.detail.value+':00+08:00')}
</script>
<template><view class="date-time"><picker mode="date" :value="date" @change="changeDate"><view>{{ date||'选择日期' }} ▾</view></picker><picker mode="time" :value="time" @change="changeTime"><view>{{ time||'选择时间' }} ▾</view></picker><text>北京时间</text></view></template>
<style scoped>.date-time{display:flex;align-items:center;gap:20rpx;flex-wrap:wrap}.date-time picker{background:#eff4f0;padding:20rpx;border-radius:8rpx}.date-time text{font-size:24rpx;color:#607266}</style>
