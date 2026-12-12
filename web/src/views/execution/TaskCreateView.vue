<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { setActiveTaskId } from '../../auth/activeTask.js'

const route = useRoute()
const router = useRouter()
const taskId = ref('')
const error = ref('')
const method = computed(() => route.meta.executionMethod || 'GROUND')

function openPlan() {
  if (!/^\d+$/.test(taskId.value.trim())) {
    error.value = '请输入任务管理模块已经创建的数字任务 ID。'
    return
  }
  setActiveTaskId(taskId.value.trim(), method.value)
  router.push({ path: `/manager/tasks/${taskId.value.trim()}/plan`, query: { method: method.value } })
}
</script>

<template>
  <main class="scope-page page-stack">
    <section class="scope-card surface-card">
      <span class="eyebrow">计划与执行模块范围</span>
      <h1>从已有任务开始编制计划</h1>
      <p>当前后端只包含计划、点位、定位核验、例外、提交、验收、无人机架次和执行概览九张表，没有任务创建、项目分派或执行人员目录接口。</p>
      <form @submit.prevent="openPlan"><label>任务管理模块提供的任务 ID<input v-model.trim="taskId" type="number" min="1" required placeholder="输入已有任务 ID" /></label><button class="primary-button">继续编制计划 →</button></form>
      <p v-if="error" class="error-text" role="alert">{{ error }}</p>
      <RouterLink to="/manager/ground" class="back-link">返回负责人工作台</RouterLink>
    </section>
  </main>
</template>

<style scoped>
.scope-page{min-height:60vh;place-items:center}.scope-card{width:min(100%,680px);padding:28px;border:1px solid #e4eae4;border-radius:16px;background:#fff}.scope-card h1{margin:7px 0;color:#2f4836;font-size:23px}.scope-card>p{color:#78877d;font-size:12px;line-height:1.8}.scope-card form{display:flex;align-items:flex-end;gap:10px;margin-top:22px}.scope-card label{display:grid;flex:1;gap:6px;color:#65756a;font-size:11px}.scope-card input{padding:11px;border:1px solid #dce4dc;border-radius:8px}.scope-card .primary-button{padding:11px 14px;border-radius:8px;background:#286345;color:#fff;font-size:11px}.error-text{color:#a1473c!important}.back-link{display:inline-block;margin-top:12px;color:#477650;font-size:11px;text-decoration:none}@media(max-width:600px){.scope-card form{align-items:stretch;flex-direction:column}.scope-card .primary-button{align-self:flex-start}}
</style>
