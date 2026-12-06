<script setup>
import ModuleIntro from '../../components/common/ModuleIntro.vue'
import modules from '../../config/modules.json'
import { ref } from 'vue'
const module = modules.find(item => item.key === 'execution')
const taskId = ref('9001')
</script>
<template>
  <ModuleIntro :module="module" />
  <section class="plan-entry">
    <h2>成员6：任务计划与现场执行</h2>
    <p>本地汇报演示任务编号为 9001。组内联调时可输入成员5提供的真实任务编号。</p>
    <label>任务编号 <input v-model.trim="taskId" inputmode="numeric" placeholder="任务编号" /></label>
    <nav v-if="taskId" class="entry-links" aria-label="成员6任务功能">
      <RouterLink class="open-plan" :to="`/execution/tasks/${encodeURIComponent(taskId)}/plan`">1 · 任务计划与发布</RouterLink>
      <RouterLink class="open-plan" :to="`/execution/tasks/${encodeURIComponent(taskId)}/field`">3 · 现场执行与 GPS 核验</RouterLink>
      <RouterLink class="open-plan" :to="`/execution/tasks/${encodeURIComponent(taskId)}/flights`">2 · 无人机架次记录</RouterLink>
    </nav>
    <p class="demo-note">演示任务需要本地启用 <code>member6-demo</code> 配置并执行数据库种子脚本。</p>
  </section>
</template>
<style scoped>
.plan-entry{margin-top:24px;padding:18px;background:#fff;border:1px solid #dae2dc;border-radius:8px}.plan-entry h2{margin:0}.plan-entry p{color:#617166}.plan-entry label{display:grid;gap:6px;max-width:380px}.plan-entry input{padding:10px;border:1px solid #cbd8ce;border-radius:5px;font:inherit}.entry-links{display:flex;flex-wrap:wrap;gap:10px}.open-plan{display:inline-block;margin-top:12px;padding:9px 14px;background:#225d3e;color:white;border-radius:5px;text-decoration:none}.demo-note{margin-top:16px;font-size:12px}
</style>
