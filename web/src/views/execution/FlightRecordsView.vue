<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { setActiveTaskId } from '../../auth/activeTask.js'
import { getPlanContext, getPlanDraft, getPlanVersion, getPlanVersions } from '../../api/execution/plan.js'
import { createFlightRecord, getExecutionProgress, getFieldExceptions, getFlightMedia, getFlightRecords, uploadFlightMedia } from '../../api/execution/flights.js'
import { submitResults } from '../../api/execution/submission.js'
import { parseGeometry } from '../../utils/coordinates.js'
import AreaTaskMap from './AreaTaskMap.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const context = ref(null)
const plan = ref(null)
const progress = ref(null)
const flights = ref([])
const exceptions = ref([])
const flightMedia = ref({})
const imageFiles = ref([])
const loading = ref(false)
const saving = ref(false)
const submitting = ref(false)
const message = ref('')
const messageKind = ref('info')
const form = reactive({ flightNo: '', startedAt: '', endedAt: '', description: '', exceptionNote: '' })
const isRunning = computed(() => ['RUNNING', 'NEEDS_CORRECTION'].includes(progress.value?.taskStatus))
const currentFlights = computed(() => flights.value.filter(flight => String(flight.executionId) === String(progress.value?.executionId)))
const completedFlights = computed(() => currentFlights.value.filter(flight => Boolean(flight.endedAt)))
const pendingExceptions = computed(() => exceptions.value.filter(item => item.status === 'PENDING'))
const planRequirements = computed(() => plan.value?.requirements?.drone || {})
const imageRequirements = computed(() => planRequirements.value.imageRequirements || {})
const planSites = computed(() => plan.value?.sites || [])
const mapWorkAreaBoundary = computed(() => parseGeometry(plan.value?.areaSnapshot?.workAreaBoundary || context.value?.workAreaBoundary || context.value?.boundary))
const mapScopeBoundary = computed(() => parseGeometry(plan.value?.areaSnapshot?.scopeBoundary || context.value?.boundary || context.value?.workAreaBoundary))
const mapTaskBoundary = computed(() => parseGeometry(plan.value?.areaSnapshot?.taskBoundary || plan.value?.areaSnapshot?.boundary || context.value?.boundary))
const hasDronePlan = computed(() => Boolean(
  planRequirements.value.surveyArea && planRequirements.value.takeoffPoint && planRequirements.value.landingPoint &&
  imageRequirements.value.resolution && imageRequirements.value.overlap && imageRequirements.value.captureMode &&
  planSites.value.some(site => site.siteType === 'LINE')
))
const imageRequirementLabel = computed(() => [
  imageRequirements.value.resolution && `分辨率 ${imageRequirements.value.resolution}`,
  imageRequirements.value.overlap && `重叠度 ${imageRequirements.value.overlap}`,
  imageRequirements.value.captureMode
].filter(Boolean).join(' · ') || '计划未填写')

function localInputTime(date) {
  const pad = value => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}
function formatDate(value) { return value ? new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }).format(new Date(value)) : '—' }
function coordinateLabel(geometry) {
  const value = parseGeometry(geometry)
  if (value?.type !== 'Point' || !Array.isArray(value.coordinates)) return '—'
  return value.coordinates.map(number => Number(number).toFixed(6)).join(', ')
}
function tell(text, kind = 'info') { message.value = text; messageKind.value = kind }
function reset() { context.value = null; plan.value = null; progress.value = null; flights.value = []; exceptions.value = []; flightMedia.value = {}; imageFiles.value = []; Object.assign(form, { flightNo: '', startedAt: '', endedAt: '', description: '', exceptionNote: '' }) }
async function load() {
  const requestedTaskId = taskId.value
  loading.value = true
  try {
    const [nextContext, nextProgress, nextFlights, nextVersions, nextExceptions] = await Promise.all([
      getPlanContext(requestedTaskId),
      getExecutionProgress(requestedTaskId),
      getFlightRecords(requestedTaskId),
      getPlanVersions(requestedTaskId),
      getFieldExceptions(requestedTaskId)
    ])
    if (requestedTaskId !== taskId.value) return
    // 已发布计划按任务当前绑定的版本读取；草稿接口在发布后不会返回这份快照。
    const currentPlanId = nextContext.currentPlanId || nextProgress?.planId
    const currentVersion = nextVersions.find(version => String(version.planId) === String(currentPlanId)) || nextVersions[0]
    const nextPlan = currentVersion
      ? await getPlanVersion(requestedTaskId, currentVersion.planId)
      : await getPlanDraft(requestedTaskId)
    if (requestedTaskId !== taskId.value) return
    context.value = nextContext
    plan.value = nextPlan
    setActiveTaskId(nextContext.taskId, nextContext.executionMethod)
    progress.value = nextProgress
    flights.value = nextFlights
    exceptions.value = nextExceptions
    const mediaResults = await Promise.allSettled(nextFlights.map(flight => getFlightMedia(requestedTaskId, flight.flightId)))
    if (requestedTaskId !== taskId.value) return
    flightMedia.value = Object.fromEntries(mediaResults.map((result, index) => [
      nextFlights[index].flightId,
      result.status === 'fulfilled' ? result.value : []
    ]))
  } catch (error) { if (requestedTaskId === taskId.value) tell(error.message || '读取架次记录失败。', 'error') }
  finally { if (requestedTaskId === taskId.value) loading.value = false }
}
watch(taskId, () => { reset(); load() }, { immediate: true })

async function saveFlight() {
  if (saving.value || !taskId.value) return
  if (form.endedAt && form.startedAt && new Date(form.endedAt).getTime() <= new Date(form.startedAt).getTime()) return tell('降落时间必须晚于起飞时间。', 'error')
  saving.value = true
  try {
    const record = await createFlightRecord(taskId.value, { ...form })
    const pendingMedia = [...imageFiles.value]
    Object.assign(form, { flightNo: '', startedAt: '', endedAt: '', description: '', exceptionNote: '' })
    if (pendingMedia.length) {
      try {
        await uploadFlightMedia(taskId.value, record.flightId, pendingMedia)
        imageFiles.value = []
        tell(`架次和 ${pendingMedia.length} 个媒体文件已保存。`, 'success')
      } catch (error) {
        tell(`架次已保存，但媒体上传失败：${error.message}。可在架次记录中重新上传。`, 'error')
      }
    } else tell('架次记录已保存。', 'success')
    await load()
  } catch (error) { tell(error.message || '保存架次记录失败。', 'error') }
  finally { saving.value = false }
}

const submissionIssues = computed(() => {
  const issues = []
  if (!isRunning.value) issues.push('任务当前状态不允许提交。')
  if (!completedFlights.value.length) issues.push('至少需要一条已填写结束时间的架次记录。')
  if (pendingExceptions.value.length) issues.push(`还有 ${pendingExceptions.value.length} 条现场例外等待处理。`)
  if (completedFlights.value.some(flight => !String(flight.description || '').trim())) {
    issues.push('请补充每条已完成架次的现场总结。')
  }
  const hasOriginalImage = completedFlights.value.some(flight => {
    const media = flightMedia.value[flight.flightId] || []
    return media.some(item => item.mediaType === 'IMAGE' || String(item.mimeType || '').startsWith('image/'))
  })
  if (completedFlights.value.length && !hasOriginalImage) issues.push('本次执行还没有上传原始影像。')
  return issues
})

async function submitForReview() {
  if (loading.value || submitting.value) return
  if (submissionIssues.value.length) return tell(`暂时不能提交：${submissionIssues.value.join('；')}`, 'error')
  submitting.value = true
  try {
    const summary = completedFlights.value.map(flight => {
      const detail = String(flight.description || '').trim()
      const exception = String(flight.exceptionNote || '').trim()
      return `架次 ${flight.flightNo}：${detail}${exception ? `；异常：${exception}` : ''}`
    }).join('\n')
    const result = await submitResults(taskId.value, summary)
    await load()
    const submissionNo = result?.submissionNo ?? result?.submission_no
    tell(submissionNo
      ? `第 ${submissionNo} 次成果已提交，任务已进入待验收。`
      : '成果已提交，任务已进入待验收。', 'success')
  } catch (error) {
    tell(error.message || '提交成果失败，请刷新后重试。', 'error')
  } finally {
    submitting.value = false
  }
}

function selectImages(event) {
  const files = [...(event.target.files || [])].filter(file => file.type.startsWith('image/') || file.type.startsWith('audio/'))
  imageFiles.value = [...imageFiles.value, ...files]
  event.target.value = ''
}
function removeImage(index) { imageFiles.value.splice(index, 1) }
function fileSize(file) { return file.size < 1024 * 1024 ? `${Math.max(1, Math.round(file.size / 1024))} KB` : `${(file.size / 1024 / 1024).toFixed(1)} MB` }
async function uploadFlightFiles(flight, event) {
  const files = [...(event.target.files || [])].filter(file => file.type.startsWith('image/') || file.type.startsWith('audio/'))
  event.target.value = ''
  if (!files.length) return tell('请选择照片或音频文件。', 'error')
  try {
    const saved = await uploadFlightMedia(taskId.value, flight.flightId, files)
    flightMedia.value[flight.flightId] = [...(flightMedia.value[flight.flightId] || []), ...saved]
    tell(`已为 ${flight.flightNo} 上传 ${saved.length} 个媒体文件。`, 'success')
  } catch (error) { tell(error.message || '媒体上传失败。', 'error') }
}
</script>

<template>
  <div class="page-stack flights-page">
    <header class="view-heading"><div><RouterLink class="back-link" to="/workbench/tasks">← 返回平台任务列表</RouterLink><span class="eyebrow">外业执行 · {{ context?.taskNo || '调查任务' }}</span><h1>无人机架次</h1><p>每次任务飞行结束后登记一条架次记录，所有架次完成后可在此统一提交验收。</p></div><div class="heading-actions"><RouterLink class="secondary-button" :to="`/execution/tasks/${taskId}/field`">现场任务</RouterLink><button v-if="isRunning" type="button" class="submit-results-button" :disabled="loading || submitting" :aria-busy="submitting" :title="submissionIssues.join('；') || '汇总已完成架次的现场说明并提交到负责人验收'" @click="submitForReview"><svg viewBox="0 0 20 20" fill="none" aria-hidden="true"><path d="M3.5 10.5 8 15l8.5-10"/><path d="M10 2.5v2"/></svg><span>{{ submitting ? '正在提交…' : '提交成果待验收' }}</span><i>›</i></button><button class="refresh-records-button" :class="{ 'is-loading': loading }" :disabled="loading || submitting" :aria-busy="loading" @click="load"><svg viewBox="0 0 20 20" fill="none" aria-hidden="true"><path d="M16.4 8A6.6 6.6 0 1 0 17 11"/><path d="M16.5 3.8V8h-4.2"/></svg><span>{{ loading ? '正在刷新…' : '刷新记录' }}</span></button></div></header>
    <p v-if="message" class="feedback-banner" :class="`feedback-${messageKind}`" role="status">{{ message }}</p>
    <section class="flight-state surface-card"><div><span class="eyebrow">当前执行状态</span><strong>{{ progress?.taskStatus === 'NEEDS_CORRECTION' ? '成果补正中' : isRunning ? '任务执行中' : progress?.taskStatus === 'PENDING_START' ? '等待开始任务' : progress?.taskStatus === 'PENDING_REVIEW' ? '等待负责人验收' : progress?.taskStatus === 'COMPLETED' ? '任务已验收完成' : '尚未开始执行' }}</strong><small>{{ currentFlights.length }} 条当前架次 · {{ flights.length }} 条历史架次</small></div><RouterLink v-if="progress?.taskStatus === 'PENDING_START'" class="primary-button" :to="`/execution/tasks/${taskId}/field`">前往现场任务开始执行 →</RouterLink><span v-else-if="isRunning" class="running-pill"><i />{{ progress?.taskStatus === 'NEEDS_CORRECTION' ? '补正期间可登记架次' : '可以登记架次' }}</span><span v-else-if="progress?.taskStatus === 'PENDING_REVIEW'" class="running-pill">成果已提交，等待负责人验收</span><span v-else-if="progress?.taskStatus === 'COMPLETED'" class="running-pill">已验收完成</span></section>

    <section class="flight-plan-section">
      <div class="section-heading"><div><span class="eyebrow">已发布计划 · {{ context?.taskNo || '无人机任务' }}</span><h2>巡查区域与执行要求</h2></div><span class="plan-version">{{ plan?.versionNo ? `计划 V${plan.versionNo}` : progress?.planId ? '已关联计划' : '未读取计划' }}</span></div>
      <div class="flight-plan-grid">
        <AreaTaskMap v-if="context?.boundary || mapWorkAreaBoundary" :work-area-boundary="mapWorkAreaBoundary" :scope-boundary="mapScopeBoundary" :task-boundary="mapTaskBoundary" :survey-area="parseGeometry(planRequirements.surveyArea)" :takeoff-point="parseGeometry(planRequirements.takeoffPoint)" :landing-point="parseGeometry(planRequirements.landingPoint)" :sites="planSites" :task-label="context?.taskNo || '无人机巡查计划'" />
        <div v-else class="plan-map-unavailable"><strong>暂无可展示的空间边界</strong><span>请确认任务关联了作业区，并已保存无人机计划。</span></div>
        <div class="flight-plan-facts">
          <div><span>作业区域</span><strong>{{ context?.workAreaName || '—' }}{{ context?.subareaName ? ` / ${context.subareaName}` : '' }}</strong></div>
          <div><span>普查区域</span><strong>{{ planRequirements.surveyArea ? '已设置多边形' : '待设置' }}</strong></div>
          <div><span>起飞点 / 降落点</span><strong>{{ coordinateLabel(planRequirements.takeoffPoint) }} / {{ coordinateLabel(planRequirements.landingPoint) }}</strong></div>
          <div><span>计划样线</span><strong>{{ planSites.length }} 条</strong></div>
          <div><span>影像要求</span><strong>{{ imageRequirementLabel }}</strong></div>
          <div><span>计划执行时间</span><strong>{{ formatDate(context?.startsAt) }} → {{ formatDate(context?.endsAt) }}</strong></div>
          <p v-if="!hasDronePlan" class="plan-missing">当前计划内容不完整。请与任务负责人核对普查区域、起降点、计划样线和影像要求。</p>
        </div>
      </div>
    </section>

    <div class="flight-layout">
      <section class="surface-card flight-form-card">
        <div class="section-heading"><div><span class="eyebrow">执行记录</span><h2>登记已完成架次</h2></div><span class="step-number">{{ String(flights.length + 1).padStart(2, '0') }}</span></div>
        <p class="subtle-text">架次编号需在本次执行中保持唯一。完成飞行后填写起止时间和现场记录。</p>
        <form class="flight-form" @submit.prevent="saveFlight">
          <label>架次编号<input v-model.trim="form.flightNo" class="form-control" required maxlength="48" placeholder="例如 F01" /></label>
          <label>起飞时间<input v-model="form.startedAt" class="form-control" required type="datetime-local" step="60" /></label>
          <label>降落时间<input v-model="form.endedAt" class="form-control" required type="datetime-local" step="60" /></label>
          <label class="wide">飞行记录<textarea v-model.trim="form.description" class="form-control" required maxlength="4000" rows="4" placeholder="记录飞行范围、天气和主要观察结果" /></label>
          <label class="wide">异常情况（如无可留空）<textarea v-model.trim="form.exceptionNote" class="form-control" maxlength="4000" rows="2" placeholder="记录设备、天气或飞行过程中的异常" /></label>
          <div class="wide flight-image-picker"><div><strong>架次原始影像</strong><small>选择照片或现场音频；保存架次时上传到项目文件存储，并关联到该架次。</small></div><label class="media-select">＋ 选择照片 / 音频<input type="file" accept="image/*,audio/*" multiple @change="selectImages" /></label><div v-if="imageFiles.length" class="flight-image-list"><div v-for="(file,index) in imageFiles" :key="`${file.name}-${file.lastModified}`"><span>▧</span><strong>{{ file.name }}</strong><small>{{ fileSize(file) }} · 待上传</small><button type="button" @click="removeImage(index)">移除</button></div></div></div>
          <button class="primary-button wide" :disabled="saving || loading || !isRunning">{{ saving ? '正在保存…' : '保存架次记录' }}</button>
        </form>
      </section>

      <section class="surface-card flight-history-card">
        <div class="section-heading"><div><span class="eyebrow">任务历史</span><h2>架次列表</h2></div><span class="site-count">{{ flights.length }} 条</span></div>
        <div v-if="flights.length" class="flight-list"><article v-for="(flight,index) in flights" :key="flight.flightId" class="flight-item"><div class="flight-item-top"><span class="flight-number">{{ flight.flightNo }}</span><small>第 {{ flights.length - index }} 次记录</small></div><div class="flight-time"><span>{{ formatDate(flight.startedAt) }}</span><i>→</i><span>{{ formatDate(flight.endedAt) }}</span></div><p>{{ flight.description }}</p><div v-if="flight.exceptionNote" class="flight-exception">{{ flight.exceptionNote }}</div><div class="flight-media-list"><strong>关联媒体（{{ flightMedia[flight.flightId]?.length || 0 }}）</strong><a v-for="media in flightMedia[flight.flightId] || []" :key="media.fileId" :href="media.contentUrl" target="_blank" rel="noopener">{{ media.originalName }} · {{ media.mimeType }}</a><label class="media-select">＋ 上传该架次媒体<input type="file" accept="image/*,audio/*" multiple @change="uploadFlightFiles(flight, $event)" /></label></div></article></div>
        <div v-else class="empty-state flight-empty"><strong>还没有架次记录</strong><span>任务开始后，完成一次飞行即可登记。</span></div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.view-heading,.flight-state,.section-heading{display:flex;align-items:center;justify-content:space-between;gap:15px}.view-heading{align-items:flex-end}.view-heading h1{margin:4px 0}.view-heading p,.subtle-text{margin:5px 0 0;color:#819087;font-size:11px}.flight-state{padding:16px 19px;border:1px solid #e4eae4;border-radius:13px;background:#fff}.flight-state>div{display:grid;gap:3px}.flight-state>div>strong{font-size:14px}.flight-state>div>small{color:#8a958d;font-size:10px}.flight-layout{display:grid;grid-template-columns:minmax(0,.96fr) minmax(0,1.04fr);gap:15px}.flight-form-card,.flight-history-card{padding:20px;border:1px solid #e5eae4;border-radius:14px;background:#fff}.section-heading h2{margin:4px 0 0;font-size:16px}.step-number,.site-count{display:grid;place-items:center;min-width:32px;height:32px;padding:0 8px;border-radius:10px;background:#eef4ef;color:#477852;font-size:10px}.flight-form{display:grid;grid-template-columns:1fr 1fr;gap:10px 12px;margin-top:17px}.flight-form label{display:grid;gap:6px;color:#66746b;font-size:10px;font-weight:600}.flight-form .wide{grid-column:1/-1}.flight-form textarea{resize:vertical}.flight-form .primary-button{justify-self:start;margin-top:4px}.form-control{width:100%;padding:10px;border:1px solid #dce4dc;border-radius:8px;background:#fff;color:#34483a;outline:none;font-size:11px}.form-control:focus{border-color:#6caa82;box-shadow:0 0 0 3px #4e9c6920}.flight-history-card{display:flex;flex-direction:column;min-height:310px}.flight-list{margin-top:10px}.flight-item{padding:14px 0;border-top:1px solid #eef1ed}.flight-item-top{display:flex;justify-content:space-between;align-items:center}.flight-number{padding:5px 9px;border-radius:7px;background:#eaf3ed;color:#34724a;font-size:11px;font-weight:700}.flight-item-top small{color:#9aa49c;font-size:9px}.flight-time{display:flex;gap:8px;align-items:center;margin-top:10px;color:#77857b;font-size:9px}.flight-time i{color:#97a59a;font-style:normal}.flight-item p{margin:9px 0 0;color:#4e6254;font-size:11px;line-height:1.7}.flight-exception{margin-top:8px;padding:9px;border-radius:7px;background:#fff3eb;color:#a45836;font-size:10px}.flight-empty{margin-top:14px}.running-pill{display:flex;align-items:center;gap:7px;padding:7px 10px;border-radius:99px;background:#eaf4eb;color:#32764b;font-size:10px}.running-pill i{width:6px;height:6px;border-radius:50%;background:#3c995d}.feedback-banner{margin:0;padding:11px 13px;border-radius:9px;background:#eef4ef;color:#597260;font-size:11px}.feedback-error{background:#fff0ec;color:#a1473c}.feedback-success{background:#eaf5ec;color:#2f7549}@media(max-width:850px){.flight-layout{grid-template-columns:1fr}}@media(max-width:560px){.view-heading,.flight-state{align-items:flex-start;flex-direction:column}.flight-form{grid-template-columns:1fr}.flight-form .wide{grid-column:auto}.flight-time{align-items:flex-start;flex-direction:column}.flight-time i{display:none}}
</style>

<style scoped>
.heading-actions{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
.submit-results-button{display:inline-flex;align-items:center;justify-content:center;gap:8px;min-height:38px;padding:8px 13px;border:1px solid #276c46;border-radius:9px;background:linear-gradient(135deg,#347b50,#236541);color:#fff;font-size:11px;font-weight:700;text-decoration:none;white-space:nowrap;box-shadow:0 3px 8px #245e3d20;transition:transform .16s ease,box-shadow .16s ease,background .16s ease}
.submit-results-button{font-family:inherit;cursor:pointer}
.submit-results-button svg{width:15px;height:15px;flex:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}
.submit-results-button i{margin-left:1px;font-size:16px;font-style:normal;line-height:1}
.submit-results-button:hover{transform:translateY(-1px);background:linear-gradient(135deg,#3d8a5b,#2b7048);box-shadow:0 6px 13px #245e3d30}
.submit-results-button:disabled{opacity:.7;cursor:wait;transform:none;box-shadow:0 3px 8px #245e3d20}
.submit-results-button:focus-visible{outline:3px solid #d1e5d6;outline-offset:2px}
.refresh-records-button{display:inline-flex;align-items:center;justify-content:center;gap:8px;min-height:38px;padding:8px 13px;border:1px solid #d5e3d7;border-radius:9px;background:linear-gradient(180deg,#fff 0%,#f7faf7 100%);color:#286344;font:inherit;font-size:11px;font-weight:650;white-space:nowrap;cursor:pointer;box-shadow:0 2px 5px #254e3510;transition:background .16s ease,border-color .16s ease,box-shadow .16s ease,transform .16s ease}
.refresh-records-button svg{width:15px;height:15px;flex:none;stroke:currentColor;stroke-width:1.7;stroke-linecap:round;stroke-linejoin:round}
.refresh-records-button:hover:not(:disabled){transform:translateY(-1px);border-color:#a9cbb2;background:#edf5ef;box-shadow:0 5px 11px #254e351a}
.refresh-records-button:focus-visible{outline:3px solid #d8e9dc;outline-offset:2px}
.refresh-records-button:disabled{cursor:wait;opacity:.75}
.refresh-records-button.is-loading svg{animation:refresh-records-spin .8s linear infinite}
@keyframes refresh-records-spin{to{transform:rotate(360deg)}}
</style>

<style scoped>
.flight-plan-section{display:grid;gap:15px;padding:19px;border:1px solid #e5eae4;border-radius:14px;background:#fff}.flight-plan-section>.section-heading{align-items:center}.flight-plan-section .section-heading h2{margin:4px 0 0;font-size:16px}.plan-version{padding:7px 10px;border-radius:8px;background:#eef4ef;color:#477852;font-size:10px}.flight-plan-grid{display:grid;grid-template-columns:minmax(0,1.15fr) minmax(260px,.85fr);align-items:start;gap:14px}.flight-plan-grid :deep(.area-task-map-card){padding:14px}.flight-plan-grid :deep(.area-task-map-host){min-height:360px;height:clamp(360px,42vh,470px)}.flight-plan-facts{display:grid;gap:0;padding:14px;border:1px solid #e9eee8;border-radius:11px;background:#fafcf9}.flight-plan-facts>div{display:grid;gap:5px;padding:11px 0;border-bottom:1px solid #e9eee8}.flight-plan-facts>div:first-child{padding-top:2px}.flight-plan-facts>div:last-of-type{border-bottom:0}.flight-plan-facts strong{color:#344b39;font-size:11px;line-height:1.6;overflow-wrap:anywhere}.plan-map-unavailable{display:grid;min-height:240px;align-content:center;gap:7px;padding:18px;border:1px dashed #dce5dc;border-radius:11px;background:#f9fbf8;color:#53675a}.plan-map-unavailable strong{font-size:12px}.plan-map-unavailable span,.plan-missing{color:#89948c;font-size:10px;line-height:1.6}.plan-missing{margin:10px 0 0;padding:10px;border-radius:8px;background:#fff5e8;color:#93652f}.flight-image-picker{display:grid;gap:10px;margin-top:4px;padding:12px;border:1px solid #e8ede8;border-radius:9px;background:#fafcf9}.flight-image-picker>div:first-child{display:grid;gap:4px}.flight-image-picker>div:first-child strong{color:#485c4d;font-size:10px}.flight-image-picker>div:first-child small{color:#8b958e;font-size:9px;font-weight:400;line-height:1.5}.flight-image-picker .media-select{justify-self:start}.flight-image-list{margin-top:1px}
@media(max-width:1000px){.flight-plan-grid{grid-template-columns:1fr}.flight-plan-grid :deep(.area-task-map-host){height:390px}}
@media(max-width:560px){.flight-plan-section{padding:14px}.flight-plan-section>.section-heading{align-items:flex-start;flex-direction:column}.flight-plan-grid :deep(.area-task-map-host){height:320px;min-height:280px}.flight-image-picker{padding:10px}}
</style>
<style scoped>
.flight-media-list{display:grid;gap:7px;margin-top:10px;padding:10px;border:1px solid #e7ece6;border-radius:8px;background:#fafcf9}
.flight-media-list>strong{color:#52675a;font-size:9px}
.flight-media-list>a{overflow-wrap:anywhere;color:#34724a;font-size:9px;text-decoration:none}
.flight-media-list>a:hover{text-decoration:underline}
.flight-media-list .media-select{justify-self:start;margin-top:3px}
.flight-form-card,.flight-history-card{box-shadow:0 8px 24px #1c44250a}
.flight-form-card .section-heading,.flight-history-card .section-heading{padding-bottom:13px;border-bottom:1px solid #edf1ec}
.flight-form-card .subtle-text{max-width:520px;line-height:1.7}
.flight-form{gap:14px 13px;margin-top:19px}
.flight-form>label:first-child{grid-column:1/-1}
.flight-form label{gap:7px;color:#53675a;font-size:10px;font-weight:650}
.flight-form .form-control{box-sizing:border-box;min-height:42px;padding:10px 12px;border-color:#dfe7df;border-radius:9px;background:#fcfdfb;color:#2c4333;font-size:11px;transition:border-color .16s ease,box-shadow .16s ease,background .16s ease}
.flight-form .form-control:hover{border-color:#b9d0bd;background:#fff}
.flight-form .form-control:focus{border-color:#65a37a;background:#fff;box-shadow:0 0 0 3px #4e9c691a}
.flight-form textarea.form-control{min-height:92px;line-height:1.7;resize:vertical}
.flight-form label:nth-child(5) textarea.form-control{min-height:72px}
.flight-form .primary-button{display:inline-flex;align-items:center;justify-content:center;justify-self:stretch;min-height:44px;margin-top:2px;padding:11px 16px;border:1px solid #1f603e;border-radius:10px;background:linear-gradient(135deg,#347d51,#205f3d);color:#fff;font-size:11px;font-weight:700;box-shadow:0 5px 13px #245e3d21;transition:transform .16s ease,box-shadow .16s ease,background .16s ease}
.flight-form .primary-button:hover:not(:disabled){transform:translateY(-1px);background:linear-gradient(135deg,#3d8a5a,#286b45);box-shadow:0 8px 17px #245e3d30}
.flight-form .primary-button:focus-visible{outline:3px solid #d4e6d8;outline-offset:2px}
.flight-form .primary-button:disabled{opacity:.5;box-shadow:none;cursor:not-allowed}
.flight-image-picker{gap:11px;margin-top:1px;padding:14px;border-color:#e2eae2;border-radius:11px;background:linear-gradient(145deg,#fbfdfb,#f4f8f3)}
.flight-image-picker .media-select,.flight-media-list .media-select{position:relative;display:inline-flex;align-items:center;justify-content:center;justify-self:start;min-height:37px;margin-top:3px;padding:8px 12px;overflow:hidden;border:1px solid #cfdfd1;border-radius:9px;background:#fff;color:#356d48;font-size:10px;font-weight:650;cursor:pointer;transition:background .16s ease,border-color .16s ease,box-shadow .16s ease,transform .16s ease}
.flight-image-picker .media-select:hover,.flight-media-list .media-select:hover{transform:translateY(-1px);border-color:#a9cbb2;background:#eff6f0;box-shadow:0 4px 10px #245e3d12}
.flight-image-picker .media-select:focus-within,.flight-media-list .media-select:focus-within{outline:3px solid #d8e9dc;outline-offset:2px}
.flight-image-picker .media-select input,.flight-media-list .media-select input{position:absolute;inset:0;width:100%;height:100%;opacity:0;cursor:pointer}
.flight-image-list{gap:7px}
.flight-image-list>div{min-height:42px;padding:8px 10px;border-color:#e5ece5;border-radius:9px;background:#fff}
.flight-image-list>div>span{display:grid;place-items:center;width:24px;height:24px;border-radius:7px;background:#edf5ee;color:#4b8059}
.flight-image-list>div>button{padding:5px 8px;border-radius:7px;background:#fff4f1;color:#a25247;font-weight:600}
.flight-image-list>div>button:hover{background:#fde9e4}
.flight-history-card{gap:0;background:linear-gradient(180deg,#fff,#fdfefd)}
.flight-list{display:grid;gap:11px;margin-top:14px}
.flight-item{padding:15px;border:1px solid #e7ede6;border-radius:12px;background:#fff;box-shadow:0 3px 9px #21472a08;transition:border-color .16s ease,box-shadow .16s ease}
.flight-item:hover{border-color:#cbdccc;box-shadow:0 7px 16px #21472a0d}
.flight-item-top{gap:12px}
.flight-number{display:inline-flex;align-items:center;min-height:27px;padding:5px 10px;border:1px solid #dceadd;border-radius:8px;background:#eff6ef;color:#2f7046;font-size:10px;letter-spacing:.04em}
.flight-item-top small{padding:5px 8px;border-radius:20px;background:#f4f6f3;color:#859188;font-size:9px}
.flight-time{display:grid;grid-template-columns:minmax(0,1fr) auto minmax(0,1fr);gap:8px;align-items:center;margin-top:12px;padding:10px 11px;border:1px solid #edf1ec;border-radius:9px;background:#f8faf7;color:#64746a;font-size:10px;font-variant-numeric:tabular-nums}
.flight-time span:last-child{text-align:right}
.flight-time i{display:grid;place-items:center;width:22px;height:22px;border-radius:50%;background:#eaf3eb;color:#4d8058;font-size:13px}
.flight-item p{margin:12px 0 0;color:#465b4b;font-size:11px;line-height:1.75;white-space:pre-wrap}
.flight-exception{margin-top:10px;padding:10px 11px;border:1px solid #f4e5d9;border-radius:9px;background:#fff7f0;color:#995b38;font-size:10px;line-height:1.6}
.flight-media-list{gap:8px;margin-top:13px;padding:12px;border-color:#e5ece4;border-radius:10px;background:#f8fbf7}
.flight-media-list>strong{color:#586d5d;font-size:10px}
.flight-media-list>a{display:flex;align-items:center;gap:7px;min-height:34px;padding:7px 9px;border:1px solid #e7eee6;border-radius:8px;background:#fff;color:#386d48;font-size:10px;line-height:1.5;transition:border-color .15s ease,background .15s ease}
.flight-media-list>a::before{content:'▧';display:grid;place-items:center;width:21px;height:21px;flex:none;border-radius:6px;background:#edf5ed;color:#4d8058}
.flight-media-list>a:hover{border-color:#c3d8c5;background:#fbfefb;text-decoration:none}
.flight-media-list .media-select{margin-top:2px}
.flight-empty{margin-top:14px;padding:22px;border-radius:12px}
@media(max-width:560px){.flight-form-card,.flight-history-card{padding:15px}.flight-form{grid-template-columns:1fr}.flight-form>label:first-child,.flight-form .wide{grid-column:auto}.flight-form .primary-button{width:100%}.flight-item{padding:12px}.flight-time{grid-template-columns:1fr;gap:5px;font-size:9px}.flight-time span:last-child{text-align:left}}
</style>
