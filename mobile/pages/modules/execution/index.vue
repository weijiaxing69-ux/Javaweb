<script setup>
import { ref } from 'vue'
const taskId = ref('9001')
function openPlan() {
  if (!taskId.value.trim()) return uni.showToast({ title: '请输入任务编号', icon: 'none' })
  uni.navigateTo({ url: `/pages/modules/execution/tasks/plan?taskId=${encodeURIComponent(taskId.value.trim())}` })
}
function openFlights() {
  if (!taskId.value.trim()) return uni.showToast({ title: '请输入任务编号', icon: 'none' })
  uni.navigateTo({ url: `/pages/modules/execution/tasks/flights?taskId=${encodeURIComponent(taskId.value.trim())}` })
}
function openField() {
  if (!taskId.value.trim()) return uni.showToast({ title: '请输入任务编号', icon: 'none' })
  uni.navigateTo({ url: `/pages/modules/execution/tasks/field?taskId=${encodeURIComponent(taskId.value.trim())}` })
}
</script>
<template>
  <view class="page">
  <view class="title">任务计划、现场执行与无人机巡查</view>
    <view class="text">当前演示覆盖计划草稿与发布、无人机巡查架次、现场 GPS 到点核验和例外处理。</view>
    <view class="card">
      <view class="card-title">打开计划草稿</view>
      <input v-model="taskId" class="input" inputmode="numeric" placeholder="本地演示填 9001；组内联调填成员5任务编号" />
      <button class="open" @tap="openPlan">进入计划草稿</button>
      <button class="open field" @tap="openField">现场执行与 GPS 核验</button>
      <button class="open flights" @tap="openFlights">无人机架次记录</button>
      <view class="hint">演示任务 9001 需要本地启用 member6-demo 配置并导入单独的演示数据。</view>
    </view>
  </view>
</template>
<style scoped>
.page{padding:20px 16px;color:#24362d}.title{font-size:23px;font-weight:700}.text{margin:8px 0 18px;color:#52665a;line-height:1.7}.card{padding:15px;background:#fff;border:1px solid #dce6dd;border-radius:9px}.card-title{font-size:17px;font-weight:700}.input{margin:12px 0;padding:10px;border:1px solid #cbd8ce;border-radius:6px}.open{background:#225d3e}.field{background:#397451}.flights{background:#526c89}.hint{margin-top:12px;color:#718075;font-size:12px;line-height:1.6}
</style>
