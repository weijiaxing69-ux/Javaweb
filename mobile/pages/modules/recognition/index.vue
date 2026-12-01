<script setup>
const entries = [
  ['样本列表', '/pages/modules/recognition/samples/list'],
  ['新建样本', '/pages/modules/recognition/samples/create'],
  ['观察列表', '/pages/modules/recognition/observations/list'],
  ['新建观察', '/pages/modules/recognition/observations/create']
]
</script>
<template>
  <view class="page">
    <view class="title">识别、样本与观察</view>
    <view class="text">成员 3：上传媒体、维护样本、记录观察。</view>
    <button v-for="[label, url] in entries" :key="url" @click="uni.navigateTo({ url })">{{ label }}</button>
    <view class="text muted">识别历史由成员 1 接入。</view>
  </view>
</template>
