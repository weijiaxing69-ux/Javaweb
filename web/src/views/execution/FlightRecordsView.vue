<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { createRecord, deleteRecord, listRecords, updateRecord } from '../../api/execution/records.js'
import { listFlightMedia, uploadFlightMedia } from '../../api/execution/media.js'
import { parseGeometry } from '../../utils/coordinates.js'
import AreaTaskMap from './AreaTaskMap.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const userId = sessionStorage.getItem('senzhi-user-id') || ''
const context = ref(null)
const plan = ref(null)
const execution = ref(null)
const flights = ref([])
const loading = ref(false)
const saving = ref(false)
const message = ref('')
const messageKind = ref('info')
const editingId = ref('')
const flightMedia = ref({})
const mediaFiles = ref([])
const mediaFileInput = ref(null)
const uploadProgress = ref(0)
const uploadingMedia = ref(false)
const form = reactive({ flight_no: '', started_at: '', ended_at: '', description: '', exception_note: '' })

function parseJson(value) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') { try { return JSON.parse(value) } catch { return {} } }
  return {}
}
function tell(text, kind = 'info') { message.value = text; messageKind.value = kind }
function toSqlDate(value) { return value ? `${value.replace('T', ' ')}:00` : null }
function toInputDate(value) { return value ? String(value).slice(0, 16).replace(' ', 'T') : '' }
function showDate(value) { return value ? new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(String(value).replace(' ', 'T'))) : '尚未结束' }

const planRequirements = computed(() => parseJson(plan.value?.requirements).drone || {})
const areaSnapshot = computed(() => parseJson(plan.value?.area_snapshot))
const taskSnapshot = computed(() => parseJson(plan.value?.task_snapshot))
const mapWorkArea = computed(() => parseGeometry(areaSnapshot.value.workAreaBoundary))
const mapScope = computed(() => parseGeometry(areaSnapshot.value.scopeBoundary || areaSnapshot.value.subareaBoundary || areaSnapshot.value.workAreaBoundary))
const mapTaskBoundary = computed(() => parseGeometry(areaSnapshot.value.taskBoundary || areaSnapshot.value.boundary || mapScope.value))
const mapSites = computed(() => (plan.value?.sites || []).map(site => ({ ...site, geometry: parseGeometry(site.geometry) })))

function resetForm() {
  editingId.value = ''
  Object.assign(form, { flight_no: '', started_at: '', ended_at: '', description: '', exception_note: '' })
  mediaFiles.value = []
  uploadProgress.value = 0
  if (mediaFileInput.value) mediaFileInput.value.value = ''
}

async function load() {
  if (!taskId.value) return tell('缺少任务 ID。', 'error')
  loading.value = true
  message.value = ''
  try {
    const [plans, sites, executions, allFlights] = await Promise.all([
      listRecords('task_plan'), listRecords('plan_site'), listRecords('field_execution'), listRecords('flight_record')
    ])
    const taskPlans = plans.filter(row => String(row.task_id) === taskId.value)
      .sort((a, b) => Number(b.version_no) - Number(a.version_no))
    const published = taskPlans.find(row => row.status === 'PUBLISHED')
    if (!published) throw new Error('该任务还没有已发布计划。')
    plan.value = { ...published, sites: sites.filter(row => String(row.plan_id) === String(published.id)).sort((a, b) => Number(a.order_no) - Number(b.order_no)) }
    execution.value = executions.find(row => String(row.task_id) === taskId.value && String(row.plan_id) === String(published.id)) || null
    context.value = {
      taskNo: taskSnapshot.value.taskNo || taskSnapshot.value.task_no || `任务 ${taskId.value}`,
      name: taskSnapshot.value.name || taskSnapshot.value.taskName || '',
      workAreaName: areaSnapshot.value.workAreaName || areaSnapshot.value.work_area_name || '作业区',
      executionMethod: taskSnapshot.value.executionMethod || taskSnapshot.value.execution_method || route.query.method || 'DRONE'
    }
    flights.value = execution.value ? allFlights.filter(row => String(row.execution_id) === String(execution.value.id)).sort((a, b) => Number(b.id) - Number(a.id)) : []
    const mediaRows = await Promise.all(flights.value.map(async flight => [String(flight.id), await listFlightMedia(taskId.value, flight.id)]))
    flightMedia.value = Object.fromEntries(mediaRows)
  } catch (error) {
    context.value = null; plan.value = null; execution.value = null; flights.value = []
    tell(error.message || '读取计划或架次失败。', 'error')
  } finally { loading.value = false }
}

async function startExecution() {
  if (!userId) return tell('当前会话缺少用户 ID，请重新选择工作身份。', 'error')
  saving.value = true
  try {
    const now = new Date().toISOString().slice(0, 19).replace('T', ' ')
    execution.value = await createRecord('field_execution', {
      task_id: Number(taskId.value), plan_id: Number(plan.value.id), started_by: Number(userId), started_at: now
    })
    tell('执行批次已创建，可以登记飞行架次。', 'success')
    await load()
  } catch (error) { tell(error.message || '创建执行批次失败。', 'error') }
  finally { saving.value = false }
}

function editFlight(flight) {
  editingId.value = String(flight.id)
  Object.assign(form, {
    flight_no: flight.flight_no,
    started_at: toInputDate(flight.started_at),
    ended_at: toInputDate(flight.ended_at),
    description: flight.description || '',
    exception_note: flight.exception_note || ''
  })
}

async function saveFlight() {
  if (!execution.value || !form.flight_no.trim() || !form.started_at || !form.description.trim()) return tell('请填写架次编号、开始时间和现场说明。', 'error')
  if (form.ended_at && new Date(form.ended_at) <= new Date(form.started_at)) return tell('结束时间必须晚于开始时间。', 'error')
  if (!userId) return tell('当前会话缺少用户 ID，请重新选择工作身份。', 'error')
  saving.value = true
  try {
    const data = {
      execution_id: Number(execution.value.id), operator_id: Number(userId), flight_no: form.flight_no.trim(),
      started_at: toSqlDate(form.started_at), ended_at: toSqlDate(form.ended_at),
      description: form.description.trim(), exception_note: form.exception_note.trim() || null
    }
    let flightId = editingId.value
    if (editingId.value) await updateRecord('flight_record', editingId.value, data)
    else {
      const saved = await createRecord('flight_record', data)
      flightId = String(saved.id)
    }
    editingId.value = String(flightId)
    const uploadedCount = mediaFiles.value.length
    if (mediaFiles.value.length) {
      uploadingMedia.value = true
      uploadProgress.value = 0
      const uploaded = await uploadFlightMedia(taskId.value, flightId, mediaFiles.value, value => { uploadProgress.value = value })
      const mediaById = new Map([...(flightMedia.value[String(flightId)] || []), ...uploaded].map(file => [String(file.file_id), file]))
      flightMedia.value = { ...flightMedia.value, [String(flightId)]: [...mediaById.values()] }
    }
    resetForm()
    tell(uploadedCount ? `架次已保存，${uploadedCount} 个原始影像文件已关联。` : '架次已保存到 flight_record。', 'success')
    await load()
  } catch (error) { tell(error.message || '保存架次或上传影像失败。', 'error') }
  finally { saving.value = false; uploadingMedia.value = false }
}

function chooseMediaFiles(event) {
  mediaFiles.value = Array.from(event.target.files || [])
  uploadProgress.value = 0
}

async function removeFlight(flight) {
  if (!window.confirm(`删除架次 ${flight.flight_no}？`)) return
  saving.value = true
  try { await deleteRecord('flight_record', flight.id); tell('架次记录已删除。', 'success'); await load() }
  catch (error) { tell(error.message || '删除架次失败。', 'error') }
  finally { saving.value = false }
}

onMounted(load)
watch(taskId, () => { resetForm(); load() })
</script>

<template>
  <div class="page-stack flights-page">
    <header class="flight-heading"><div><span class="eyebrow">外业执行 · {{ context?.taskNo || `任务 ${taskId}` }}</span><h1>无人机巡查计划与架次</h1><p>计划读取 task_plan / plan_site；架次读写 flight_record。</p></div><div class="heading-actions"><RouterLink v-if="execution" :to="`/field/tasks/${taskId}/submission`">提交成果 →</RouterLink><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '读取中…' : '刷新' }}</button></div></header>
    <p v-if="message" class="feedback-banner" :class="`feedback-${messageKind}`" role="status">{{ message }}</p>
    <section v-if="plan" class="flight-plan surface-card">
      <div class="flight-plan-title"><div><span class="eyebrow">已发布计划 V{{ plan.version_no }}</span><h2>{{ context?.taskNo }} · {{ context?.workAreaName }}</h2></div><button v-if="!execution" class="primary-button" :disabled="saving" @click="startExecution">{{ saving ? '创建中…' : '开始本次执行' }}</button><span v-else class="running-label">执行批次 #{{ execution.id }}</span></div>
      <div class="flight-plan-grid">
        <AreaTaskMap :work-area-boundary="mapWorkArea" :scope-boundary="mapScope" :task-boundary="mapTaskBoundary" :survey-area="parseGeometry(planRequirements.surveyArea)" :takeoff-point="parseGeometry(planRequirements.takeoffPoint)" :landing-point="parseGeometry(planRequirements.landingPoint)" :sites="mapSites" :task-label="`${context?.taskNo} · 无人机计划`" />
        <div class="plan-facts"><p><span>普查区域</span><strong>{{ planRequirements.surveyArea ? '已设置' : '未设置' }}</strong></p><p><span>起飞点</span><strong>{{ planRequirements.takeoffPoint ? '已设置' : '未设置' }}</strong></p><p><span>降落点</span><strong>{{ planRequirements.landingPoint ? '已设置' : '未设置' }}</strong></p><p><span>计划样线</span><strong>{{ mapSites.filter(site => site.site_type === 'LINE').length }} 条</strong></p><p class="media-note">架次原始影像会写入媒体样本，并与本架次及计划版本关联。</p></div>
      </div>
    </section>
    <div v-if="execution" class="flight-layout">
      <section class="surface-card flight-form-card"><div class="section-heading"><div><span class="eyebrow">架次记录</span><h2>{{ editingId ? '编辑架次' : '新增架次' }}</h2></div><span class="step-number">{{ String(flights.length + 1).padStart(2, '0') }}</span></div>
        <form class="flight-form" @submit.prevent="saveFlight">
          <label>架次编号<input v-model.trim="form.flight_no" required maxlength="48" placeholder="例如 F01" /></label>
          <label>开始时间<input v-model="form.started_at" required type="datetime-local" /></label>
          <label>结束时间<input v-model="form.ended_at" type="datetime-local" /></label>
          <label class="wide">现场说明<textarea v-model.trim="form.description" required rows="4" placeholder="记录飞行区域、天气和主要观察结果" /></label>
          <label class="wide">异常情况<textarea v-model.trim="form.exception_note" rows="2" placeholder="如无异常可留空" /></label>
          <label class="wide">原始影像或音频<input ref="mediaFileInput" type="file" accept="image/*,audio/*" multiple @change="chooseMediaFiles" /></label>
          <small v-if="mediaFiles.length" class="selected-media">已选 {{ mediaFiles.length }} 个文件：{{ mediaFiles.map(file=>file.name).join('、') }}</small>
          <div v-if="uploadingMedia" class="wide upload-progress"><span :style="{ width: `${uploadProgress}%` }" /></div>
          <div class="wide form-actions"><button class="primary-button" :disabled="saving">{{ saving ? '保存中…' : editingId ? '保存修改' : '保存架次' }}</button><button v-if="editingId" class="secondary-button" type="button" @click="resetForm">取消编辑</button></div>
        </form>
      </section>
      <section class="surface-card flight-history-card"><div class="section-heading"><div><span class="eyebrow">数据库记录</span><h2>架次列表</h2></div><span class="step-number">{{ flights.length }}</span></div>
        <article v-for="flight in flights" :key="flight.id" class="flight-row"><div><strong>{{ flight.flight_no }}</strong><small>{{ showDate(flight.started_at) }} → {{ showDate(flight.ended_at) }}</small><p>{{ flight.description }}</p><small v-if="flight.exception_note" class="flight-exception">异常：{{ flight.exception_note }}</small><div v-if="flightMedia[String(flight.id)]?.length" class="flight-media-list"><a v-for="file in flightMedia[String(flight.id)]" :key="file.file_id" :href="file.content_url" target="_blank" rel="noopener">{{ file.original_name }} · {{ file.media_type === 'IMAGE' ? '原始影像' : '音频' }}</a></div><small v-else class="no-media">尚未上传原始影像。</small></div><div class="row-actions"><button type="button" @click="editFlight(flight)">编辑</button><button type="button" class="delete-action" :disabled="saving" @click="removeFlight(flight)">删除</button></div></article>
        <p v-if="!flights.length" class="empty-text">尚无架次记录。</p>
      </section>
    </div>
    <section v-else-if="plan" class="surface-card empty-text">请先开始本次执行，再创建架次。</section>
    <section v-else-if="!loading" class="surface-card empty-text">没有可用的已发布无人机计划。请返回负责人工作台检查任务 ID 和计划状态。</section>
  </div>
</template>

<style scoped>
.flight-heading,.flight-plan-title,.section-heading{display:flex;align-items:center;justify-content:space-between;gap:14px}.flight-heading{align-items:flex-end}.flight-heading h1{margin:5px 0}.flight-heading p,.empty-text{color:#7d8a80;font-size:11px}.feedback-banner{padding:10px 12px;border-radius:8px;background:#eef4ef;color:#597260;font-size:11px}.feedback-error{background:#fff0ec;color:#a1473c}.feedback-success{background:#eaf5ec;color:#2f7549}.flight-plan,.flight-form-card,.flight-history-card{padding:18px;border:1px solid #e4eae4;border-radius:13px;background:#fff}.flight-plan-title h2,.section-heading h2{margin:4px 0;font-size:16px}.flight-plan-grid{display:grid;grid-template-columns:minmax(0,1.2fr) minmax(220px,.8fr);gap:14px;margin-top:14px}.flight-plan-grid :deep(.area-task-map-host){height:360px}.plan-facts{display:grid;align-content:start;gap:0;padding:12px;border:1px solid #edf0ec;border-radius:9px;background:#fafcf9}.plan-facts p{display:flex;justify-content:space-between;gap:10px;margin:0;padding:10px 0;border-bottom:1px solid #edf0ec;color:#76847a;font-size:10px}.plan-facts strong{color:#405a47}.plan-facts .media-note{display:block;margin-top:8px;padding:10px;border:0;border-radius:8px;background:#fff4e6;color:#8b683a;line-height:1.6}.running-label,.step-number{padding:7px 10px;border-radius:8px;background:#edf4ef;color:#39734b;font-size:10px}.flight-layout{display:grid;grid-template-columns:1fr 1fr;gap:14px}.section-heading{margin-bottom:14px}.flight-form{display:grid;grid-template-columns:1fr 1fr;gap:11px}.flight-form label{display:grid;gap:5px;color:#65756a;font-size:10px}.flight-form input,.flight-form textarea{width:100%;padding:9px;border:1px solid #dce4dc;border-radius:8px;color:#354b3b;font:inherit}.flight-form textarea{resize:vertical}.flight-form .wide{grid-column:1/-1}.form-actions,.row-actions{display:flex;gap:8px}.form-actions button,.row-actions button{padding:8px 11px;border:1px solid #dce4dc;border-radius:7px;background:#fff;color:#477353;font-size:10px}.form-actions .primary-button{border:0;background:#286345;color:#fff}.flight-row{display:flex;justify-content:space-between;gap:12px;padding:12px 0;border-top:1px solid #edf0ec}.flight-row>div:first-child{display:grid;gap:5px}.flight-row strong{color:#344c3b;font-size:12px}.flight-row small,.flight-row p{margin:0;color:#7d8a80;font-size:10px}.flight-row p{line-height:1.6}.row-actions{align-items:flex-start;flex:none}.row-actions .delete-action{color:#a94b3d}.flight-exception{color:#a45c39!important}.empty-text{padding:15px;border-radius:9px;background:#f7f9f6;line-height:1.6}
.flight-form input[type=file]{background:#f9fbf8}.selected-media,.no-media{color:#819087;font-size:9px;line-height:1.5}.upload-progress{height:6px;overflow:hidden;border-radius:9px;background:#edf1ec}.upload-progress span{display:block;height:100%;border-radius:9px;background:#4e9a67;transition:width .2s}.flight-media-list{display:grid;gap:4px;margin-top:4px}.flight-media-list a{color:#34754a;font-size:9px}
@media(max-width:900px){.flight-plan-grid,.flight-layout{grid-template-columns:1fr}}@media(max-width:600px){.flight-heading,.flight-plan-title{align-items:flex-start;flex-direction:column}.flight-form{grid-template-columns:1fr}.flight-form .wide{grid-column:auto}}
</style>

<style scoped>
.heading-actions{display:flex;align-items:center;gap:8px}.heading-actions a{padding:8px 10px;border:1px solid #dce4dc;border-radius:7px;color:#477353;font-size:10px;text-decoration:none}
</style>
