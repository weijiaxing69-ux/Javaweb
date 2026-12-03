<script setup>
import { ref } from 'vue'
import { request } from '../../api/http.js'
const status = ref('尚未检查')
const busy = ref(false)
async function check() {
  busy.value = true
  try { const data = await request('/api/health'); status.value = data.status === 'UP' ? 'Java 后端进程已连接（未检测数据库或外部 API）' : '未知状态' }
  catch (error) { status.value = error.message + '，请确认后端已启动' }
  finally { busy.value = false }
}
</script>
<template><h1>森知野生动植物识别与知识服务平台</h1><p>正式工程开发入口。六个业务模块已分目录，业务功能尚未实现。</p><section><h2>环境联通检查</h2><button :disabled="busy" @click="check">{{ busy ? '检查中…' : '检查 Java 后端' }}</button><p role="status">{{ status }}</p><p><a href="/teaching/servlet/echo" target="_blank" rel="noopener">Servlet 示例</a> · <a href="/teaching/jsp" target="_blank" rel="noopener">JSP 表单示例</a></p></section><h2>协作方式</h2><p>每位成员负责自己模块的数据设计、Java 接口、桌面页面、移动页面和测试。先阅读根目录 docs 中的约定。</p></template>
