<script setup>
import ModuleIntro from '../../components/common/ModuleIntro.vue'
import modules from '../../config/modules.json'
import { ref } from 'vue'
const module = modules.find(item => item.key === 'execution')
const taskId = ref('')
</script>
<template>
  <ModuleIntro :module="module" />
  <section class="plan-entry">
    <h2>计划草稿</h2>
    <p>输入成员5提供的任务编号，打开成员6负责的计划草稿页。</p>
    <label>任务编号 <input v-model.trim="taskId" inputmode="numeric" placeholder="任务编号" /></label>
    <RouterLink v-if="taskId" class="open-plan" :to="`/execution/tasks/${encodeURIComponent(taskId)}/plan`">打开计划草稿</RouterLink>
    <RouterLink v-if="taskId" class="open-plan" :to="`/execution/tasks/${encodeURIComponent(taskId)}/flights`">无人机架次记录</RouterLink>
  </section>
</template>
<style scoped>
.plan-entry{margin-top:24px;padding:18px;background:#fff;border:1px solid #dae2dc;border-radius:8px}.plan-entry h2{margin:0}.plan-entry p{color:#617166}.plan-entry label{display:grid;gap:6px;max-width:380px}.plan-entry input{padding:10px;border:1px solid #cbd8ce;border-radius:5px;font:inherit}.open-plan{display:inline-block;margin-top:12px;padding:9px 14px;background:#225d3e;color:white;border-radius:5px;text-decoration:none}
</style>
