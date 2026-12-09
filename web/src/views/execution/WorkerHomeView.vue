<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { listRecords } from '../../api/execution/records.js'

const route = useRoute()
const router = useRouter()
const records = ref([])
const plans = ref([])
const loading = ref(false)
const error = ref('')
const taskIdInput = ref('')
const method = computed(() => route.meta.executionMethod || 'GROUND')
const methodLabel = computed(() => method.value === 'DRONE' ? '无人机巡查' : '地面走查')
const userId = sessionStorage.getItem('senzhi-user-id') || ''

function parseJson(value) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') { try { return JSON.parse(value) } catch { return {} } }
  return {}
}

const visibleExecutions = computed(() => records.value.filter(execution => {
  if (userId && String(execution.started_by) !== userId) return false
  const plan = plans.value.find(item => String(item.id) === String(execution.plan_id))
  const snapshot = parseJson(plan?.task_snapshot)
  const executionMethod = snapshot.executionMethod || snapshot.execution_method || ''
  return !executionMethod || executionMethod === method.value
}).map(execution => {
  const plan = plans.value.find(item => String(item.id) === String(execution.plan_id))
  const snapshot = parseJson(plan?.task_snapshot)
  const area = parseJson(plan?.area_snapshot)
  return {
    ...execution,
    taskNo: snapshot.taskNo || snapshot.task_no || `任务 ${execution.task_id}`,
    taskName: snapshot.name || snapshot.taskName || `任务 ${execution.task_id}`,
    workAreaName: area.workAreaName || '作业区未记录',
    versionNo: plan?.version_no || '—',
    stateLabel: execution.ended_at ? '执行记录已结束' : '执行中'
  }
}))

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [executionRows, planRows] = await Promise.all([listRecords('field_execution'), listRecords('task_plan')])
    records.value = executionRows
    plans.value = planRows
  } catch (e) { error.value = e.message || '读取现场执行记录失败。'; records.value = []; plans.value = [] }
  finally { loading.value = false }
}

function openTask(taskId) {
  if (!/^\d+$/.test(String(taskId))) { error.value = '请输入任务管理模块提供的数字任务 ID。'; return }
  const path = method.value === 'DRONE' ? `/field/tasks/${taskId}/flights` : `/field/tasks/${taskId}`
  router.push({ path, query: { method: method.value } })
}

onMounted(load)
watch(method, load)
</script>

<template>
  <div class="page-stack worker-home">
    <section class="welcome-banner worker-banner"><div><span class="eyebrow light-eyebrow">外业执行工作台</span><h1>{{ methodLabel }}执行记录</h1><p>查看已写入现场执行批次的记录。计划和定位证据由执行相关数据表保存。</p></div><div class="banner-emblem">{{ method === 'DRONE' ? '飞' : '野' }}</div></section>

    <section class="surface-card task-id-entry"><div><span class="eyebrow">打开任务</span><h2>输入已分派任务 ID</h2><p>任务接收和人员分派由任务管理模块维护；此处不提供虚构的待办任务列表。</p></div><form @submit.prevent="openTask(taskIdInput)"><label>任务 ID<input v-model.trim="taskIdInput" type="number" min="1" required placeholder="例如 9001" /></label><button class="primary-button">打开现场页 →</button></form></section>

    <header class="task-list-heading"><div><span class="eyebrow">执行表 field_execution</span><h2>我的{{ methodLabel }}记录 <span>{{ visibleExecutions.length }}</span></h2></div><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '读取中…' : '刷新' }}</button></header>
    <p v-if="error" class="inline-error" role="alert">{{ error }}</p>
    <div v-if="loading && !records.length" class="surface-card task-list-empty"><strong>正在读取执行批次…</strong></div>
    <div v-else-if="visibleExecutions.length" class="worker-execution-list">
      <article v-for="execution in visibleExecutions" :key="execution.id" class="surface-card worker-execution-card">
        <div><span class="eyebrow">执行批次 #{{ execution.id }} · 计划 V{{ execution.versionNo }}</span><h3>{{ execution.taskName }}</h3><p>{{ execution.taskNo }} · {{ execution.workAreaName }}</p><small>{{ execution.started_at }}{{ execution.ended_at ? ` — ${execution.ended_at}` : ' — 尚未结束' }}</small></div>
        <div class="worker-card-actions"><span :class="execution.ended_at ? 'finished-chip' : 'running-chip'">{{ execution.stateLabel }}</span><button class="primary-button" @click="openTask(execution.task_id)">查看记录 →</button><button v-if="method === 'DRONE'" class="secondary-button" @click="router.push(`/field/tasks/${execution.task_id}/flights`)" >架次</button></div>
      </article>
    </div>
    <section v-else class="surface-card task-list-empty"><span class="empty-illustration">◎</span><h3>还没有{{ methodLabel }}执行记录</h3><p>待分派任务列表没有包含在当前九张执行数据表中。收到任务 ID 后可从上方进入现场页。</p></section>
  </div>
</template>

<style scoped>
.task-id-entry{display:flex;align-items:center;justify-content:space-between;gap:20px;padding:20px 22px}.task-id-entry h2{margin:4px 0;font-size:17px}.task-id-entry p{max-width:610px;margin:0;color:#7d8a80;font-size:11px;line-height:1.6}.task-id-entry form{display:flex;align-items:flex-end;gap:9px;flex:none}.task-id-entry label{display:grid;gap:5px;color:#637268;font-size:10px}.task-id-entry input{width:150px;padding:9px 10px;border:1px solid #dce4dc;border-radius:8px}.task-id-entry .primary-button{padding:10px 13px;white-space:nowrap}.task-list-heading{display:flex;justify-content:space-between;align-items:center}.task-list-heading h2{display:flex;align-items:center;gap:9px;margin:4px 0;font-size:20px}.task-list-heading h2 span{display:grid;place-items:center;min-width:23px;height:23px;padding:0 6px;border-radius:99px;background:#eaf2eb;color:#3c7550;font-size:10px}.task-list-heading button,.secondary-button{padding:8px 12px;border:1px solid #dbe4dc;border-radius:8px;background:#fff;color:#486c52;font-size:10px}.worker-execution-list{display:grid;gap:12px}.worker-execution-card{display:flex;justify-content:space-between;align-items:center;gap:20px;padding:18px 20px}.worker-execution-card h3{margin:5px 0;font-size:15px}.worker-execution-card p{margin:0 0 5px;color:#637268;font-size:11px}.worker-execution-card small{color:#8d9890;font-size:10px}.worker-card-actions{display:flex;align-items:center;gap:8px}.worker-card-actions .primary-button,.worker-card-actions .secondary-button{padding:9px 11px;border-radius:8px;font-size:10px}.running-chip,.finished-chip{padding:6px 9px;border-radius:50px;background:#eaf3ec;color:#327348;font-size:9px;white-space:nowrap}.finished-chip{background:#f0f2ef;color:#758279}.task-list-empty{display:grid;justify-items:center;gap:8px;min-height:220px;padding:36px 20px;text-align:center}.task-list-empty h3{margin:4px 0 0;color:#314638;font-size:17px}.task-list-empty p{margin:0;color:#88948c;font-size:11px}.empty-illustration{display:grid;place-items:center;width:48px;height:48px;border-radius:15px;background:#edf4ed;color:#458054;font-size:21px}.inline-error{margin:0;padding:10px 12px;border-radius:8px;background:#fff0ec;color:#a1473c;font-size:11px}
@media(max-width:760px){.task-id-entry,.worker-execution-card{align-items:stretch;flex-direction:column}.task-id-entry form{align-items:stretch;flex-direction:column}.task-id-entry input{width:100%}.worker-card-actions{flex-wrap:wrap}}
</style>
