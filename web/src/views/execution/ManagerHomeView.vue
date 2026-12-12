<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { listRecords } from '../../api/execution/records.js'

const route = useRoute()
const router = useRouter()
const plans = ref([])
const loading = ref(false)
const error = ref('')
const taskIdInput = ref('')
const method = computed(() => route.meta.executionMethod || 'GROUND')
const methodLabel = computed(() => method.value === 'DRONE' ? '无人机巡查' : '地面走查')

function parseJson(value) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') { try { return JSON.parse(value) } catch { return {} } }
  return {}
}

const tasks = computed(() => {
  const grouped = new Map()
  for (const row of plans.value) {
    const snapshot = parseJson(row.task_snapshot)
    const area = parseJson(row.area_snapshot)
    const taskKey = String(row.task_id)
    const taskMethod = snapshot.executionMethod || snapshot.execution_method || ''
    if (taskMethod && taskMethod !== method.value) continue
    const current = grouped.get(taskKey)
    if (!current) {
      grouped.set(taskKey, {
        taskId: row.task_id,
        taskNo: snapshot.taskNo || snapshot.task_no || `任务 ${row.task_id}`,
        name: snapshot.name || snapshot.taskName || snapshot.task_name || '',
        workAreaName: area.workAreaName || area.work_area_name || '未填写作业区',
        executionMethod: taskMethod || method.value,
        latestVersion: Number(row.version_no) || 0,
        draft: row.status === 'DRAFT',
        publishedCount: row.status === 'PUBLISHED' ? 1 : 0,
        updatedAt: row.updated_at || row.published_at || ''
      })
      continue
    }
    if (Number(row.version_no) > current.latestVersion) {
      current.latestVersion = Number(row.version_no)
      current.draft = row.status === 'DRAFT'
      current.updatedAt = row.updated_at || row.published_at || ''
      current.workAreaName = area.workAreaName || area.work_area_name || current.workAreaName
      current.name = snapshot.name || snapshot.taskName || snapshot.task_name || current.name
      current.taskNo = snapshot.taskNo || snapshot.task_no || current.taskNo
    }
    if (row.status === 'PUBLISHED') current.publishedCount += 1
  }
  return [...grouped.values()].sort((a, b) => Number(b.taskId) - Number(a.taskId))
})

async function load() {
  loading.value = true
  error.value = ''
  try { plans.value = await listRecords('task_plan') }
  catch (e) { error.value = e.message || '读取计划记录失败。'; plans.value = [] }
  finally { loading.value = false }
}

function openPlan(taskId) {
  router.push({ path: `/manager/tasks/${taskId}/plan`, query: { method: method.value } })
}

function openInputTask() {
  // number 输入框会把 v-model 的值转成数字，所以先转字符串再 trim。
  const id = String(taskIdInput.value ?? '').trim()
  if (!/^\d+$/.test(id)) { error.value = '请输入任务模块中已有的数字任务 ID。'; return }
  error.value = ''
  openPlan(id)
}

onMounted(load)
watch(method, load)
</script>

<template>
  <div class="page-stack manager-home">
    <section class="welcome-banner"><div><span class="eyebrow light-eyebrow">计划负责人工作台</span><h1>{{ methodLabel }}计划</h1><p>管理本模块的计划草稿、计划点和已发布版本。</p></div><div class="banner-emblem">{{ method === 'DRONE' ? '飞' : '野' }}</div></section>

    <section class="surface-card task-id-entry">
      <div><span class="eyebrow">新建计划草稿</span><h2>输入任务 ID</h2><p>任务基础信息和分派由任务管理模块维护；输入已有任务 ID 后，在下一页选择作业区并编制计划。</p></div>
      <form @submit.prevent="openInputTask"><label>任务 ID<input v-model.trim="taskIdInput" type="number" min="1" placeholder="例如 9001" required /></label><button class="primary-button" type="submit">开始编制计划 →</button></form>
    </section>

    <header class="task-list-heading"><div><span class="eyebrow">执行表 task_plan</span><h2>已有任务计划 <span>{{ tasks.length }}</span></h2></div><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '读取中…' : '刷新' }}</button></header>
    <p v-if="error" class="inline-error" role="alert">{{ error }}</p>
    <div v-if="loading && !plans.length" class="surface-card task-list-empty"><strong>正在读取计划记录…</strong></div>
    <div v-else-if="tasks.length" class="task-card-grid">
      <article v-for="task in tasks" :key="task.taskId" class="surface-card task-card">
        <div class="task-card-top"><span class="task-method">{{ methodLabel }}</span><span class="status-chip" :class="task.draft ? 'status-draft' : 'status-approved'">{{ task.draft ? '有未发布草稿' : '已发布' }}</span></div>
        <div class="task-title"><h3>{{ task.name || task.taskNo }}</h3><span>{{ task.taskNo }}</span></div>
        <p class="task-date">{{ task.workAreaName }} · 任务 ID {{ task.taskId }}</p>
        <div class="task-card-metrics"><span>已发布版本 <strong>{{ task.publishedCount }}</strong></span><span>{{ task.latestVersion ? `最新版本 V${task.latestVersion}` : '尚无版本' }}</span></div>
        <div class="task-card-actions"><button class="primary-button" @click="openPlan(task.taskId)">{{ task.draft ? '继续编辑草稿' : task.publishedCount ? '查看版本 / 新建修订' : '开始编制' }}</button><RouterLink v-if="task.publishedCount" :to="`/manager/tasks/${task.taskId}/acceptance`">查看验收</RouterLink><RouterLink :to="{ path: '/manager/overview', query: { taskId: task.taskId } }">执行概览</RouterLink></div>
      </article>
    </div>
    <section v-else class="surface-card task-list-empty"><span class="empty-illustration">▤</span><h3>当前类型还没有计划记录</h3><p>输入已有任务 ID 开始编制；新草稿会保存到 task_plan 和 plan_site。</p></section>
  </div>
</template>

<style scoped>
.task-id-entry{display:flex;align-items:center;justify-content:space-between;gap:20px;padding:20px 22px}.task-id-entry h2{margin:4px 0;font-size:17px}.task-id-entry p{max-width:610px;margin:0;color:#7d8a80;font-size:11px;line-height:1.6}.task-id-entry form{display:flex;align-items:flex-end;gap:9px;flex:none}.task-id-entry label{display:grid;gap:5px;color:#637268;font-size:10px}.task-id-entry input{width:150px;padding:9px 10px;border:1px solid #dce4dc;border-radius:8px}.task-id-entry .primary-button{padding:10px 13px;white-space:nowrap}.task-list-heading,.task-card-top,.task-title,.task-card-actions{display:flex;align-items:center;justify-content:space-between;gap:12px}.task-list-heading h2{display:flex;align-items:center;gap:9px;margin:4px 0;font-size:20px}.task-list-heading h2 span{display:grid;place-items:center;min-width:23px;height:23px;padding:0 6px;border-radius:99px;background:#eaf2eb;color:#3c7550;font-size:10px}.task-list-heading button{padding:8px 12px;border:1px solid #dbe4dc;border-radius:8px;background:#fff;color:#486c52;font-size:10px}.task-card-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px}.task-card{padding:18px;border:1px solid #e5eae4;border-radius:14px;background:#fff}.task-method{padding:6px 8px;border-radius:7px;background:#eef5ef;color:#447351;font-size:10px;font-weight:600}.status-chip{padding:5px 9px;border-radius:99px;background:#eef1ed;color:#67766c;font-size:9px}.status-draft{background:#fff3dd;color:#986319}.status-approved{background:#e8f4ea;color:#267346}.task-title{align-items:flex-start;margin:15px 0 7px}.task-title h3{margin:0;color:#263c2e;font-size:16px}.task-title>span,.task-date{color:#849087;font-size:10px}.task-date{margin:0}.task-card-metrics{display:flex;gap:18px;margin:15px 0;padding:11px 0;border-top:1px solid #edf0ec;border-bottom:1px solid #edf0ec;color:#869188;font-size:10px}.task-card-metrics strong{color:#3b6948;font-size:13px}.task-card-actions{justify-content:flex-start}.task-card-actions button{padding:9px 12px;border-radius:8px;background:#28734a;color:#fff;font-size:10px}.task-list-empty{display:grid;justify-items:center;gap:8px;min-height:220px;padding:36px 20px;text-align:center}.task-list-empty h3{margin:4px 0 0;color:#314638;font-size:17px}.task-list-empty p{margin:0;color:#88948c;font-size:11px}.empty-illustration{display:grid;place-items:center;width:48px;height:48px;border-radius:15px;background:#edf4ed;color:#458054;font-size:21px}.inline-error{margin:0;padding:10px 12px;border-radius:8px;background:#fff0ec;color:#a1473c;font-size:11px}
@media(max-width:760px){.task-id-entry{align-items:stretch;flex-direction:column}.task-id-entry form{align-items:stretch;flex-direction:column}.task-id-entry input{width:100%}.task-card-grid{grid-template-columns:1fr}.task-title{align-items:flex-start;flex-direction:column}.task-list-heading{align-items:flex-start}}
.task-card-actions{justify-content:flex-start;flex-wrap:wrap}.task-card-actions a{padding:9px 12px;border:1px solid #dce4dc;border-radius:8px;background:#fff;color:#477353;font-size:10px;text-decoration:none}
</style>
