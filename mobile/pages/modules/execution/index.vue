<script setup>
import { ref } from 'vue'
const taskId = ref('')
function openPlan() {
  if (!taskId.value.trim()) return uni.showToast({ title: '请输入任务编号', icon: 'none' })
  uni.navigateTo({ url: `/pages/modules/execution/tasks/plan?taskId=${encodeURIComponent(taskId.value.trim())}` })
}
function openFlights() {
  if (!taskId.value.trim()) return uni.showToast({ title: '请输入任务编号', icon: 'none' })
  uni.navigateTo({ url: `/pages/modules/execution/tasks/flights?taskId=${encodeURIComponent(taskId.value.trim())}` })
}
</script>
<template>
  <view class="page">
    <view class="title">任务计划、执行与验收</view>
    <view class="text">成员6负责计划草稿、发布版本、现场执行、GPS核验、成果验收、无人机架次和统计。</view>
    <view class="card">
      <view class="card-title">打开计划草稿</view>
      <input v-model="taskId" class="input" inputmode="numeric" placeholder="输入成员5提供的任务编号" />
      <button class="open" @tap="openPlan">进入计划草稿</button>
      <button class="open flights" @tap="openFlights">无人机架次记录</button>
      <view class="hint">任务列表与登录权限待成员1、成员5接口接入；此处只用于按任务编号进入页面。</view>
    </view>
  </view>
</template>
<style scoped>
.page{padding:20px 16px;color:#24362d}.title{font-size:23px;font-weight:700}.text{margin:8px 0 18px;color:#52665a;line-height:1.7}.card{padding:15px;background:#fff;border:1px solid #dce6dd;border-radius:9px}.card-title{font-size:17px;font-weight:700}.input{margin:12px 0;padding:10px;border:1px solid #cbd8ce;border-radius:6px}.open{background:#225d3e}.hint{margin-top:12px;color:#718075;font-size:12px;line-height:1.6}
</style>
