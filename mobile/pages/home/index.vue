<script setup>
import { ref } from 'vue'
import { request } from '../../services/request.js'
const status = ref('尚未检查')
async function check() {
  try { const data = await request('/api/health'); status.value = data.status === 'UP' ? '后端进程可达（未检查数据库）' : '未知状态' }
  catch (error) { status.value = error.message }
}
</script>
<template><view class="page"><view class="title">森知平台</view><view class="text">移动端开发骨架，业务功能尚未实现。</view><button @click="check">检查后端连接</button><view class="text">{{ status }}</view></view></template>
