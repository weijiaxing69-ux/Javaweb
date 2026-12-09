<script setup>
import ModuleIntro from '../../components/common/ModuleIntro.vue'
import modules from '../../config/modules.json'
const module = modules.find(item => item.key === 'execution')
</script>
<template>
  <ModuleIntro :module="module" />
  <section class="plan-entry"><h2>任务计划与现场执行</h2><p>任务、计划发布、现场执行和成果验收在统一工作台中管理。</p><RouterLink class="open-plan" to="/manager">打开任务列表 →</RouterLink></section>
</template>
<style scoped>
.plan-entry{margin-top:24px;padding:18px;background:#fff;border:1px solid #dae2dc;border-radius:8px}.plan-entry h2{margin:0}.plan-entry p{color:#617166}.open-plan{display:inline-block;margin-top:12px;padding:9px 14px;background:#225d3e;color:white;border-radius:5px;text-decoration:none}
</style>
