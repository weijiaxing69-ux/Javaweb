<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getWorkArea } from '../../api/fieldwork/index.js'
import { listRecords } from '../../api/execution/records.js'
import { setActiveTaskId } from '../../auth/activeTask.js'
import { parseGeometry } from '../../utils/coordinates.js'
import AreaTaskMap from './AreaTaskMap.vue'

const route = useRoute()
const router = useRouter()
const areaId = computed(() => String(route.params.workAreaId || ''))
const area = ref(null)
const tasks = ref([])
const selectedTaskId = ref('')
const loading = ref(false)
const error = ref('')

function parseJson(value) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') { try { return JSON.parse(value) } catch { return {} } }
  return {}
}
const workBoundary = computed(() => parseGeometry(area.value?.boundaryJson || area.value?.boundary))
const selectedTask = computed(() => tasks.value.find(item => String(item.taskId) === selectedTaskId.value) || tasks.value[0] || null)
const selectedPlan = computed(() => selectedTask.value?.latestPlan || null)
const areaSnapshot = computed(() => parseJson(selectedPlan.value?.area_snapshot))
const taskBoundary = computed(() => parseGeometry(areaSnapshot.value.taskBoundary || areaSnapshot.value.boundary || areaSnapshot.value.scopeBoundary))
const scopeBoundary = computed(() => parseGeometry(areaSnapshot.value.scopeBoundary || areaSnapshot.value.subareaBoundary || workBoundary.value))
const planSites = computed(() => selectedPlan.value?.sites || [])

async function load() {
  if (!areaId.value) return
  loading.value = true; error.value = ''
  try {
    const [areaData, plans, siteRows] = await Promise.all([getWorkArea(areaId.value), listRecords('task_plan'), listRecords('plan_site')])
    area.value = areaData
    const matched = plans.filter(plan => {
      const snapshot = parseJson(plan.area_snapshot)
      const snapshotId = snapshot.workAreaId ?? snapshot.work_area_id
      return String(snapshotId || '') === areaId.value || (!snapshotId && (snapshot.workAreaName || snapshot.work_area_name) === areaData.name)
    })
    const grouped = new Map()
    for (const plan of matched) {
      const taskId = String(plan.task_id)
      let task = grouped.get(taskId)
      const snapshot = parseJson(plan.task_snapshot)
      const planArea = parseJson(plan.area_snapshot)
      const current = task?.latestPlan
      if (!task) {
        task = {
          taskId,
          taskNo: snapshot.taskNo || snapshot.task_no || `任务 ${taskId}`,
          name: snapshot.name || snapshot.taskName || snapshot.task_name || '',
          method: snapshot.executionMethod || snapshot.execution_method || 'GROUND',
          workAreaName: planArea.workAreaName || areaData.name,
          subareaName: planArea.subareaName || '',
          subareaCode: planArea.subareaCode || '',
          versions: [], latestPlan: null
        }
        grouped.set(taskId, task)
      }
      task.versions.push(plan)
      if (!current || Number(plan.version_no) > Number(current.version_no)) {
        task.latestPlan = { ...plan, sites: siteRows.filter(site => String(site.plan_id) === String(plan.id)).sort((a, b) => Number(a.order_no) - Number(b.order_no)) }
        task.taskNo = snapshot.taskNo || snapshot.task_no || task.taskNo
        task.name = snapshot.name || snapshot.taskName || snapshot.task_name || task.name
        task.method = snapshot.executionMethod || snapshot.execution_method || task.method
        task.subareaName = planArea.subareaName || task.subareaName
        task.subareaCode = planArea.subareaCode || task.subareaCode
      }
    }
    tasks.value = [...grouped.values()].sort((a, b) => Number(b.taskId) - Number(a.taskId))
    const queryTask = String(route.query.taskId || '')
    selectedTaskId.value = tasks.value.some(task => task.taskId === queryTask) ? queryTask : tasks.value[0]?.taskId || ''
  } catch (cause) { area.value = null; tasks.value = []; error.value = cause.message || '读取作业区或区内计划失败。' }
  finally { loading.value = false }
}

function openPlan(task) {
  if (!task) return
  setActiveTaskId(task.taskId, task.method)
  router.push({ path: `/manager/tasks/${task.taskId}/plan`, query: { method: task.method } })
}

onMounted(load)
watch(() => route.params.workAreaId, load)
</script>

<template>
  <div class="area-tasks-page page-stack">
    <header class="area-heading"><div><RouterLink class="back-link" to="/fieldwork">← 返回作业区</RouterLink><span class="eyebrow">调查任务 · 区域与区内计划</span><h1>{{ area?.name || '作业区' }}</h1><p>当前执行模块只读取计划快照；作业区、分区和任务基础数据由对应业务模块维护。</p></div><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '读取中…' : '刷新' }}</button></header>
    <p v-if="error" class="feedback error">{{ error }}</p>
    <div class="area-crumb"><span>作业区</span><i>›</i><strong>{{ area?.name || areaId }}</strong><template v-if="selectedTask?.subareaName"><i>›</i><strong>{{ selectedTask.subareaCode }} {{ selectedTask.subareaName }}</strong></template><i>›</i><span>计划任务</span></div>
    <section class="area-summary surface-card"><div><span class="eyebrow">长期作业区边界</span><h2>{{ area?.name || '作业区' }}</h2><p>WGS84 · 边界版本 {{ area?.boundaryVersion || '—' }}</p></div><div><strong>{{ tasks.length }}</strong><span>份任务计划</span></div><p class="scope-note">新建任务、选择项目和人员不属于当前九张执行表接口。请由任务管理模块创建任务后，在负责人工作台输入任务 ID。</p></section>
    <div class="area-layout">
      <AreaTaskMap :work-area-boundary="workBoundary" :scope-boundary="scopeBoundary" :task-boundary="taskBoundary" :sites="planSites" :survey-area="parseGeometry(parseJson(selectedPlan?.requirements).drone?.surveyArea)" :takeoff-point="parseGeometry(parseJson(selectedPlan?.requirements).drone?.takeoffPoint)" :landing-point="parseGeometry(parseJson(selectedPlan?.requirements).drone?.landingPoint)" :task-label="selectedTask ? `${selectedTask.taskNo} · ${selectedTask.name}` : area?.name" />
      <section class="surface-card task-list"><header><div><span class="eyebrow">task_plan</span><h2>区内任务计划</h2></div><span class="step-number">{{ tasks.length }}</span></header>
        <button v-for="task in tasks" :key="task.taskId" class="task-card" :class="{ selected: selectedTaskId === task.taskId }" @click="selectedTaskId = task.taskId"><span class="method-badge">{{ task.method === 'DRONE' ? '无人机' : '地面走查' }}</span><strong>{{ task.taskNo }} · {{ task.name || '未命名任务' }}</strong><small>{{ task.subareaCode ? `${task.subareaCode} ${task.subareaName}` : '整个作业区' }} · ID {{ task.taskId }}</small><small>当前计划 V{{ task.latestPlan?.version_no }} · {{ task.latestPlan?.status === 'PUBLISHED' ? '已发布' : '草稿' }} · 共 {{ task.versions.length }} 个版本</small><span class="task-actions"><span>{{ task.latestPlan?.sites?.length || 0 }} 个计划点/样线</span><b @click.stop="openPlan(task)">打开计划 →</b></span></button>
        <p v-if="!tasks.length && !loading" class="empty-text">这个作业区暂时没有关联的计划记录。</p>
      </section>
    </div>
  </div>
</template>

<style scoped>
.area-heading,.area-summary,.task-list>header{display:flex;align-items:center;justify-content:space-between;gap:14px}.area-heading{align-items:flex-end}.area-heading h1{margin:5px 0}.area-heading p,.area-summary p{margin:5px 0;color:#819087;font-size:10px;line-height:1.6}.back-link{display:block;margin-bottom:10px;color:#4f7c5c;font-size:10px;text-decoration:none}.area-crumb{display:flex;align-items:center;gap:8px;padding:9px 12px;border-radius:8px;background:#eaf2e7;color:#617a67;font-size:10px}.area-crumb i{color:#98a99b;font-style:normal}.area-summary,.task-list{padding:16px;border:1px solid #e3eae2;border-radius:13px;background:#fff}.area-summary h2,.task-list h2{margin:4px 0;color:#2d4936;font-size:15px}.area-summary>div:nth-child(2){display:grid;justify-items:center;gap:3px;min-width:80px;color:#829087;font-size:9px}.area-summary>div:nth-child(2) strong{color:#2f6842;font-size:22px}.scope-note{max-width:440px;padding:9px;border-radius:8px;background:#fff4e6;color:#8a6739!important}.area-layout{display:grid;grid-template-columns:minmax(0,1.15fr) minmax(300px,.85fr);gap:14px;align-items:start}.task-list>header{margin-bottom:10px}.step-number{padding:7px 9px;border-radius:8px;background:#edf4ef;color:#39734b;font-size:10px}.task-card{display:grid;width:100%;gap:6px;margin-bottom:8px;padding:11px;border:1px solid #e7ece6;border-radius:9px;background:#fff;color:#43584a;text-align:left;cursor:pointer}.task-card.selected{border-color:#8eb898;background:#f6faf5}.task-card strong{font-size:10px}.task-card small{color:#849087;font-size:9px}.method-badge{justify-self:start;padding:4px 7px;border-radius:99px;background:#edf4ee;color:#447151;font-size:9px}.task-actions{display:flex;justify-content:space-between;align-items:center;padding-top:7px;border-top:1px solid #edf0ec;color:#829087;font-size:9px}.task-actions b{color:#39734b;font-size:9px}.empty-text{color:#819087;font-size:10px}.feedback{padding:10px;border-radius:8px;font-size:10px}.error{background:#fff0ec;color:#a1473c}@media(max-width:900px){.area-layout{grid-template-columns:1fr}}@media(max-width:650px){.area-heading,.area-summary{align-items:flex-start;flex-direction:column}.area-summary>div:nth-child(2){justify-items:start}}
</style>
