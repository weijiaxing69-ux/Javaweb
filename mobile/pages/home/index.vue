<script setup>
function work(){uni.switchTab({url:'/pages/workbench/index'})}
function settings(){uni.switchTab({url:'/pages/profile/index'})}
</script>
<template><view class="page"><view class="hero"><view class="title">森知平台</view><view class="text">让每一次发现都有记录</view><view class="text">单位协作 · 空间区域 · 调查任务</view></view><view class="panel"><view class="subtitle">野外调查工作台</view><view class="text">管理单位与项目，绘制作业区和分区，安排调查任务与执行人员。</view><button @tap="work">进入工作台</button><button @tap="settings">服务连接与个人中心</button></view></view></template>
<style scoped>.hero{background:#1d4b32;color:white;padding:45rpx 30rpx;border-radius:18rpx}.panel{margin-top:30rpx;padding:28rpx;background:white;border-radius:14rpx}.subtitle{font-size:34rpx;font-weight:600}</style>
