<script setup>
import { ref } from 'vue'
import { request } from '../../api/http.js'

// 首页只做模块导览和后端连通性检查，不承载业务数据。
const status = ref('尚未检查')
const busy = ref(false)

// 点击按钮后请求 /api/health；后端返回 {status:"UP"} 只代表 Java 进程存活。
async function check() {
  busy.value = true
  try {
    const data = await request('/api/health')
    status.value = data.status === 'UP' ? 'Java 后端进程已连接' : '未知状态'
  } catch (error) {
    status.value = error.message + '，请确认后端已启动'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="knowledge-home">
    <h1>物种图鉴与知识服务</h1>
    <p>成员2模块：分类树、物种图鉴、收藏、知识关系、科普文章、知道问答与引用。</p>

    <section class="card">
      <h2>进入模块</h2>
      <p><RouterLink class="button" to="/knowledge">打开物种图鉴</RouterLink></p>
      <p class="hint">登录后可以浏览已审核物种、收藏、查看知识关系图，并使用知道问答。</p>
    </section>

    <section class="card">
      <h2>课程知识点示例</h2>
      <p>
        <a href="/teaching/servlet/echo" target="_blank" rel="noopener">Servlet 示例</a> ·
        <a href="/teaching/jsp" target="_blank" rel="noopener">JSP 动态列表/编辑</a> ·
        <a href="/teaching/jdbc" target="_blank" rel="noopener">JDBC 查询</a>
      </p>
      <p class="hint">JSP 页面会展示 AOP 切面的调用统计。</p>
    </section>

    <section class="card">
      <h2>环境联通检查</h2>
      <button :disabled="busy" @click="check">{{ busy ? '检查中…' : '检查 Java 后端' }}</button>
      <p role="status">{{ status }}</p>
    </section>
  </div>
</template>
