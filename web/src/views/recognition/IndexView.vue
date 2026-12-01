<script setup>
import modules from '../../config/modules.json'
const module = modules.find(item => item.key === 'recognition')
</script>

<template>
  <h1>{{ module.title }}</h1>
  <p class="lead">从媒体文件建立可追溯样本，再把样本整理为个人观察记录。</p>
  <div class="entry-grid">
    <RouterLink class="entry-card" to="/recognition/samples">
      <strong>样本管理</strong>
      <span>上传、预览、关联物种并维护样本</span>
    </RouterLink>
    <RouterLink class="entry-card" to="/recognition/observations">
      <strong>我的观察</strong>
      <span>记录时间、生境、位置和关联样本</span>
    </RouterLink>
    <div class="entry-card muted">
      <strong>识别历史</strong>
      <span>由成员 1 的识别模块提供</span>
    </div>
  </div>
</template>
