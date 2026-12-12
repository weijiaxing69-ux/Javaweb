<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getPlanContext, getPlanVersion, getPlanVersions } from '../../api/execution/plan.js'
import { getExecutionProgress, getFieldExceptions, getFlightRecords, getTaskMedia } from '../../api/execution/flights.js'
import { getAcceptance, getSubmissions, submitResults } from '../../api/execution/submission.js'
import { parseGeometry } from '../../utils/coordinates.js'
import MediaAudioPlayer from '../../components/common/MediaAudioPlayer.vue'
import AreaTaskMap from './AreaTaskMap.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const progress = ref(null)
const context = ref(null)
const exceptions = ref([])
const flights = ref([])
const submissions = ref([])
const taskMedia = ref([])
const acceptance = ref(null)
const planVersion = ref(null)
const summary = ref('')
const loading = ref(false)
const submitting = ref(false)
const evidencePage = ref(1)
const evidencePageSize = 5
const message = ref('')
const messageKind = ref('info')
const isDroneTask = computed(() => context.value?.executionMethod === 'DRONE')
const currentFlights = computed(() => flights.value.filter(item => item.executionId === progress.value?.executionId))
const executionMedia = computed(() => taskMedia.value.filter(item => item.targetType === 'FIELD_EXECUTION_SITE' || (isDroneTask.value && item.targetType === 'FLIGHT_RECORD')))
const planSites = computed(() => planVersion.value?.sites || progress.value?.sites || [])
const visiblePlanSites = computed(() => planSites.value.slice((evidencePage.value - 1) * evidencePageSize, evidencePage.value * evidencePageSize))
const evidencePageCount = computed(() => Math.max(1, Math.ceil(planSites.value.length / evidencePageSize)))
const mapAreaSnapshot = computed(() => planVersion.value?.areaSnapshot || {})
const mapWorkArea = computed(() => parseGeometry(mapAreaSnapshot.value.workAreaBoundary || context.value?.workAreaBoundary || context.value?.boundary))
const mapScope = computed(() => parseGeometry(mapAreaSnapshot.value.scopeBoundary || context.value?.subareaBoundary || context.value?.boundary || context.value?.workAreaBoundary))
const mapTaskBoundary = computed(() => parseGeometry(mapAreaSnapshot.value.taskBoundary || mapAreaSnapshot.value.boundary || context.value?.boundary))
const pendingExceptions = computed(() => exceptions.value.filter(item => item.status === 'PENDING'))

const readiness = computed(() => {
  if (!progress.value) return { ready: false, checks: ['任务执行数据尚未载入。'] }
  const waivedSiteIds = new Set(exceptions.value.filter(item => item.status === 'APPROVED' && item.waiveArrival && item.siteId).map(item => item.siteId))
  const satisfied = progress.value.sites.filter(site => site.mustVisit && (site.arrivalResult === 'PASSED' || waivedSiteIds.has(site.siteId))).length
  const pendingExceptions = exceptions.value.filter(item => item.status === 'PENDING').length
  const completedFlights = currentFlights.value.filter(item => item.endedAt).length
  const checks = []
  if (satisfied < progress.value.requiredSiteCount) checks.push(`必到样点：${satisfied}/${progress.value.requiredSiteCount} 已通过核验或获批豁免`)
  if (pendingExceptions) checks.push(`${pendingExceptions} 条现场情况等待负责人处理`)
  if (isDroneTask.value && ['RUNNING', 'NEEDS_CORRECTION'].includes(progress.value.taskStatus) && completedFlights === 0) checks.push('至少登记一个已完成的无人机架次')
  if (!['RUNNING', 'NEEDS_CORRECTION'].includes(progress.value.taskStatus)) checks.push('任务需要处于执行中或补正阶段')
  return { ready: checks.length === 0, checks, satisfied, completedFlights }
})

function tell(text, kind = 'info') { message.value = text; messageKind.value = kind }
function reset() { context.value = null; progress.value = null; exceptions.value = []; flights.value = []; submissions.value = []; taskMedia.value = []; acceptance.value = null; planVersion.value = null; evidencePage.value = 1; summary.value = '' }
function statusLabel(status) { return ({ PENDING: '等待验收', RETURNED: '已退回', APPROVED: '已通过' })[status] || status || '—' }
function formatDate(value) { return value ? new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }).format(new Date(value)) : '—' }
function normalizeSubmissions(items) {
  return items.map(item => {
    const id = item.id ?? item.submissionId
    const reviewed = String(acceptance.value?.submissionId || '') === String(id) ? acceptance.value : null
    return {
      ...item,
      submissionId: id,
      submittedAt: item.createdAt ?? item.submittedAt,
      opinion: reviewed?.opinion || '',
      reviewedAt: reviewed?.createdAt || ''
    }
  })
}
function coordinateLabel(site) {
  const geometry = parseGeometry(site.geometry)
  if (geometry?.type !== 'Point' || !Array.isArray(geometry.coordinates)) return site.siteType === 'LINE' ? `样线 · ${geometry?.coordinates?.length || 0} 个节点` : '计划坐标未设置'
  return geometry.coordinates.map(value => Number(value).toFixed(6)).join(', ')
}
function progressFor(site) { return progress.value?.sites?.find(item => String(item.siteId) === String(site.siteId)) || site }
function arrivalLabel(value) { return ({ PASSED: '核验通过', FAILED: '未通过', NOT_CHECKED: '未核验' })[value] || '未核验' }

async function load() {
  const requestedTaskId = taskId.value
  loading.value = true
  try {
    const [nextContext, nextProgress, nextExceptions, nextFlights, nextSubmissions, nextAcceptance, nextVersions, nextMedia] = await Promise.all([
      getPlanContext(requestedTaskId), getExecutionProgress(requestedTaskId), getFieldExceptions(requestedTaskId), getFlightRecords(requestedTaskId), getSubmissions(requestedTaskId), getAcceptance(requestedTaskId), getPlanVersions(requestedTaskId), getTaskMedia(requestedTaskId)
    ])
    if (requestedTaskId !== taskId.value) return
    context.value = nextContext
    progress.value = nextProgress
    exceptions.value = nextExceptions
    flights.value = nextFlights
    acceptance.value = nextAcceptance
    submissions.value = normalizeSubmissions(nextSubmissions)
    taskMedia.value = nextMedia
    const currentVersion = nextVersions.find(version => String(version.planId) === String(nextContext.currentPlanId)) || nextVersions[0]
    planVersion.value = currentVersion ? await getPlanVersion(requestedTaskId, currentVersion.planId) : null
    if (requestedTaskId !== taskId.value) return
    evidencePage.value = Math.min(evidencePage.value, Math.max(1, Math.ceil((planVersion.value?.sites?.length ?? nextProgress.sites?.length ?? 0) / evidencePageSize)))
  } catch (error) { if (requestedTaskId === taskId.value) tell(error.message || '读取成果提交信息失败。', 'error') }
  finally { if (requestedTaskId === taskId.value) loading.value = false }
}
watch(taskId, () => { reset(); load() }, { immediate: true })

async function submit() {
  if (!readiness.value.ready) return tell('还没有满足提交条件，请先完成上方检查项。', 'error')
  if (!summary.value.trim()) return tell('请填写本次现场调查总结。', 'error')
  submitting.value = true
  try {
    await submitResults(taskId.value, summary.value.trim())
    tell('成果已提交，现场上传的媒体会随任务记录提供给负责人验收。', 'success')
    summary.value = ''
    await load()
  } catch (error) { tell(error.message || '提交成果失败。', 'error') }
  finally { submitting.value = false }
}

function submissionFiles(submission) {
  return taskMedia.value.filter(item => item.targetType === 'TASK_SUBMISSION' && String(item.targetId) === String(submission.submissionId))
}
</script>

<template>
  <div class="page-stack submission-page">
    <header class="view-heading"><div><RouterLink class="back-link" :to="`/execution/tasks/${taskId}/field`">← 返回现场执行</RouterLink><span class="eyebrow">外业执行 · {{ context?.taskNo || '任务' }}</span><h1>现场成果与提交验收</h1><p>提交前对照发布计划核验样点、现场情况与无人机架次；负责人处理意见会保留在成果历史中。</p></div><button type="button" class="submission-refresh-button" :disabled="loading" @click="load"><span aria-hidden="true">↻</span>{{ loading ? '刷新中…' : '刷新任务' }}</button></header>
    <p v-if="message" class="feedback-banner" :class="`feedback-${messageKind}`" role="status">{{ message }}</p>
    <section v-if="context" class="submission-context surface-card"><div><span class="eyebrow">{{ context.projectName || '调查项目' }}</span><strong>{{ context.taskNo }} · {{ context.workAreaName || '作业区' }}<template v-if="context.subareaName"> / {{ context.subareaCode }} {{ context.subareaName }}</template></strong><small>{{ isDroneTask ? '无人机巡查' : '地面走查' }} · 计划快照 V{{ planVersion?.versionNo || '—' }} · {{ statusLabel(progress?.taskStatus) }}</small></div><span class="submission-context-date">计划时间 {{ formatDate(context.startsAt) }} 至 {{ formatDate(context.endsAt) }}</span></section>
    <section v-if="context" class="submission-evidence-grid"><div class="submission-map-panel"><AreaTaskMap :work-area-boundary="mapWorkArea" :scope-boundary="mapScope" :task-boundary="mapTaskBoundary" :sites="planSites" :task-label="`${context.taskNo} · 已发布空间计划`" /></div><div class="surface-card execution-evidence-list"><div class="section-heading"><div><span class="eyebrow">本次执行</span><h2>点位、例外与架次</h2></div><span class="site-count">{{ planSites.length }} 项</span></div><div class="execution-site-list"><article v-for="site in visiblePlanSites" :key="site.siteId || site.code"><div><strong>{{ site.code }} · {{ site.name }}</strong><small>{{ coordinateLabel(site) }}<template v-if="site.siteType === 'POINT'"> · {{ site.mustVisit ? '必到' : '非必到' }} · {{ progressFor(site)?.lastDistanceM != null ? `距计划点 ${progressFor(site).lastDistanceM} 米` : '尚无到达距离' }}</template></small><small>材料要求：照片 {{ site.minPhotos ?? 0 }} 张 · 音频 {{ site.minAudio ?? 0 }} 条</small><small v-if="site.siteType === 'POINT' && progressFor(site)?.lastCheckedAt">{{ formatDate(progressFor(site).lastCheckedAt) }} · 精度{{ progressFor(site).lastAccuracyOk ? '符合' : '未符合' }}</small></div><span class="status-chip" :class="`status-${(progressFor(site)?.arrivalResult || 'not_checked').toLowerCase()}`">{{ site.siteType === 'LINE' ? '计划样线' : arrivalLabel(progressFor(site)?.arrivalResult) }}</span></article><div v-if="!planSites.length" class="empty-state"><strong>暂无计划点位</strong><span>负责人发布计划后会显示在这里。</span></div></div><footer class="execution-pager"><span>第 {{ evidencePage }} / {{ evidencePageCount }} 页 · 每页 {{ evidencePageSize }} 项</span><div><button :disabled="evidencePage <= 1" @click="evidencePage--">上一页</button><button :disabled="evidencePage >= evidencePageCount" @click="evidencePage++">下一页</button></div></footer><div class="execution-summary-row"><span>当前执行：{{ progress?.passedSiteCount ?? 0 }}/{{ progress?.requiredSiteCount ?? 0 }} 个必到点通过</span><span>{{ pendingExceptions.length }} 条例外待处理 · {{ currentFlights.filter(item => item.endedAt).length }} 个已完成架次</span></div><div v-if="exceptions.length" class="execution-exceptions"><strong>现场情况</strong><article v-for="item in exceptions" :key="item.exceptionId"><span>{{ item.reason }}</span><small>{{ item.status === 'PENDING' ? '等待负责人处理' : item.status === 'APPROVED' ? '已批准' : '未批准' }} · {{ item.reviewNote || '尚无处理意见' }}</small></article></div><div v-if="currentFlights.length" class="execution-flights"><strong>无人机架次</strong><article v-for="flight in currentFlights" :key="flight.flightId"><span>{{ flight.flightNo }} · {{ formatDate(flight.startedAt) }} 至 {{ formatDate(flight.endedAt) }}</span><small>{{ flight.description }}</small></article></div></div></section>
    <div class="submission-layout">
      <section class="surface-card submission-card">
        <div class="section-heading"><div><span class="eyebrow">成果总结</span><h2>提交本次执行成果</h2></div><span class="step-number">{{ String(submissions.length + 1).padStart(2, '0') }}</span></div>
        <p class="subtle-text">大平台会在提交时固定保存点位进度快照；负责人随后在成果验收页处理本次提交。</p>
        <section class="completion-standard"><strong>任务完成标准</strong><ol><li>所有必到样点核验通过，或负责人批准了到达豁免。</li><li>所有现场例外都已处理，没有待办申请。</li><li>{{ isDroneTask ? '无人机任务至少登记一架已完成的架次。' : '地面任务不要求无人机架次。' }}</li><li>填写调查总结并提交，负责人通过验收后任务状态变为“已完成”。</li></ol></section>
        <div class="readiness-card" :class="readiness.ready ? 'readiness-ready' : 'readiness-waiting'"><div class="readiness-head"><strong>{{ readiness.ready ? '已满足提交条件' : '还需要完成几项工作' }}</strong><span>{{ readiness.ready ? '✓' : '!' }}</span></div><ul v-if="readiness.checks.length"><li v-for="check in readiness.checks" :key="check">{{ check }}</li></ul><div v-else class="readiness-counts"><span>必到样点 {{ readiness.satisfied }}/{{ progress?.requiredSiteCount ?? 0 }}</span><span>已完成架次 {{ readiness.completedFlights }}</span></div></div>
        <form @submit.prevent="submit">
          <label class="field-label">现场调查总结<textarea v-model.trim="summary" class="form-control" required maxlength="4000" rows="7" placeholder="记录调查范围、主要观察结果、现场条件和需要交接的信息" /></label>
          <section class="submission-uploaded-media">
            <div class="submission-uploaded-heading"><strong>现场已上传媒体</strong><span>{{ executionMedia.length }} 个</span></div>
            <div v-if="executionMedia.length" class="submission-uploaded-list">
              <figure v-for="media in executionMedia" :key="media.fileId">
                <img v-if="media.mediaType === 'IMAGE'" :src="media.contentUrl" :alt="media.originalName" />
                <MediaAudioPlayer v-else :src="media.contentUrl" :label="media.originalName" />
                <a :href="media.contentUrl" target="_blank" rel="noopener">{{ media.originalName }}</a>
                <small>{{ media.sourceLabel || '现场采集' }} · {{ media.mimeType }}</small>
              </figure>
            </div>
            <div v-else class="submission-media-empty">现场执行页面还没有上传照片或音频。</div>
            <small>媒体在现场执行时上传并关联到任务点位；此处只查看，不需要重复提交。</small>
          </section>
          <div class="form-foot"><small>{{ summary.length }}/4000 字</small><button class="primary-button" :disabled="submitting || !readiness.ready || !summary.trim()">{{ submitting ? '正在提交…' : '提交成果并等待验收' }}</button></div>
        </form>
      </section>
      <section class="surface-card submission-history-card"><div class="section-heading"><div><span class="eyebrow">任务提交记录</span><h2>成果历史</h2></div><span class="site-count">{{ submissions.length }} 次</span></div><div v-if="submissions.length" class="submission-list"><article v-for="item in submissions" :key="item.submissionId" class="submission-item"><div class="submission-item-head"><div><strong>第 {{ item.submissionNo }} 次提交</strong><small>{{ formatDate(item.submittedAt) }} · {{ item.submittedByName || '外业执行人员' }}</small></div><span class="status-chip" :class="`status-${item.status?.toLowerCase()}`">{{ statusLabel(item.status) }}</span></div><p>{{ item.summary }}</p><div class="submission-metrics"><span>执行批次 {{ item.executionId }}</span><span>提交时已保存执行快照</span></div><div v-if="submissionFiles(item).length" class="submission-media-list"><strong>关联媒体</strong><a v-for="media in submissionFiles(item)" :key="media.fileId" :href="media.contentUrl" target="_blank" rel="noopener">{{ media.originalName }} · {{ media.mimeType }}</a></div><div v-if="item.opinion" class="acceptance-opinion"><small>负责人验收意见</small><p>{{ item.opinion }}</p><span v-if="item.reviewedAt">{{ formatDate(item.reviewedAt) }}</span></div></article></div><div v-else class="empty-state"><strong>暂无成果提交</strong><span>准备好执行记录后，可以在左侧提交第一份成果。</span></div></section>
    </div>
  </div>
</template>

<style scoped>
.view-heading,.section-heading,.form-foot{display:flex;justify-content:space-between;align-items:center;gap:16px}.view-heading{align-items:flex-end}.view-heading h1{margin:4px 0}.view-heading p,.subtle-text{margin:5px 0 0;color:#819087;font-size:11px}.submission-layout{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1fr);gap:15px}.submission-card,.submission-history-card{padding:20px;border:1px solid #e5eae4;border-radius:14px;background:#fff}.section-heading h2{margin:4px 0 0;font-size:16px}.step-number,.site-count{display:grid;place-items:center;min-width:32px;height:32px;padding:0 8px;border-radius:10px;background:#eef4ef;color:#477852;font-size:10px}.completion-standard{margin-top:13px;padding:13px;border:1px solid #e7ece6;border-radius:10px;background:#f9fbf8}.completion-standard>strong{color:#3b5943;font-size:11px}.completion-standard ol{display:grid;gap:6px;margin:9px 0 0;padding-left:18px;color:#758178;font-size:10px;line-height:1.6}.readiness-card{margin-top:14px;padding:13px;border-radius:10px}.readiness-ready{background:#edf7ef;color:#2c7046}.readiness-waiting{background:#fff6e8;color:#91611f}.readiness-head{display:flex;justify-content:space-between;align-items:center;font-size:11px}.readiness-head span{display:grid;place-items:center;width:21px;height:21px;border-radius:50%;background:#ffffffa8;font-size:11px}.readiness-card ul{display:grid;gap:5px;margin:10px 0 0;padding-left:17px;color:#8a682f;font-size:10px}.readiness-counts{display:flex;gap:14px;margin-top:9px;color:#6c8171;font-size:10px}.field-label{display:grid;gap:6px;margin:15px 0;color:#65746a;font-size:10px;font-weight:600}.form-control{width:100%;padding:10px 11px;border:1px solid #dce4dc;border-radius:8px;background:#fff;color:#34483a;outline:none;font-size:11px}.form-control:focus{border-color:#6caa82;box-shadow:0 0 0 3px #4e9c6920}.form-control textarea{resize:vertical}.form-foot{align-items:flex-end}.form-foot small{color:#9aa59d;font-size:9px}.primary-button{padding:10px 14px;border-radius:8px;background:#267248;color:#fff;font-size:11px;font-weight:600}.primary-button:hover{background:#1a5e39}.submission-history-card{display:flex;flex-direction:column;gap:13px}.submission-list{display:grid;gap:10px}.submission-item{padding:14px;border:1px solid #edf0ec;border-radius:11px;background:#fcfdfb}.submission-item-head{display:flex;justify-content:space-between;align-items:center;gap:10px}.submission-item-head>div{display:grid;gap:3px}.submission-item-head strong{font-size:11px}.submission-item-head small{color:#929c95;font-size:9px}.status-chip{padding:5px 8px;border-radius:99px;background:#eef1ed;color:#67766c;font-size:9px}.status-pending{background:#fff3dd;color:#986319}.status-returned{background:#fff0ec;color:#a34a40}.status-approved{background:#e8f4ea;color:#267346}.submission-item>p{margin:10px 0;color:#526458;font-size:10px;line-height:1.7;white-space:pre-wrap}.submission-metrics{display:flex;flex-wrap:wrap;gap:7px}.submission-metrics span{padding:5px 7px;border-radius:6px;background:#f2f5f1;color:#7d8980;font-size:9px}.acceptance-opinion{margin-top:11px;padding:10px;border-left:2px solid #5b9568;border-radius:0 7px 7px 0;background:#f0f6f0}.acceptance-opinion small,.acceptance-opinion span{color:#7e8d81;font-size:9px}.acceptance-opinion p{margin:4px 0;color:#405747;font-size:10px}.empty-state{display:grid;gap:4px;margin-top:5px;padding:17px;border:1px dashed #dce5dc;border-radius:11px;background:#fafcf9;color:#324b3b}.empty-state strong{font-size:12px}.empty-state span{color:#859188;font-size:10px}.feedback-banner{margin:0;padding:11px 13px;border-radius:9px;background:#eef4ef;color:#597260;font-size:11px}.feedback-error{background:#fff0ec;color:#a1473c}.feedback-success{background:#eaf5ec;color:#2f7549}@media(max-width:850px){.submission-layout{grid-template-columns:1fr}}@media(max-width:550px){.view-heading{align-items:flex-start;flex-direction:column}.form-foot{align-items:stretch;flex-direction:column}.form-foot button{width:100%}}
</style>

<style scoped>
.execution-pager{display:flex;align-items:center;justify-content:space-between;gap:8px;color:#8b968e;font-size:8px}.execution-pager>div{display:flex;gap:5px}.execution-pager button{padding:5px 7px;border:1px solid #dce5dc;border-radius:6px;background:#fff;color:#4e6955;font-size:8px}.execution-pager button:disabled{opacity:.4}
</style>

<style scoped>
.submission-context{display:flex;align-items:center;justify-content:space-between;gap:18px;padding:15px 18px;border:1px solid #e5eae4;border-radius:12px;background:#fff}.submission-context>div{display:grid;gap:4px;min-width:0}.submission-context strong{color:#354d3a;font-size:13px}.submission-context small,.submission-context-date{color:#859188;font-size:9px}.submission-evidence-grid{display:grid;grid-template-columns:minmax(0,1.05fr) minmax(0,.95fr);align-items:start;gap:14px}.submission-map-panel{min-width:0}.submission-map-panel :deep(.area-task-map-card){padding:15px}.submission-map-panel :deep(.area-task-map-host){height:clamp(380px,46vh,510px);min-height:360px}.execution-evidence-list{display:grid;gap:11px;min-width:0;padding:17px;border:1px solid #e5eae4;border-radius:14px;background:#fff}.execution-evidence-list .section-heading{margin-bottom:0}.execution-evidence-list .section-heading h2{margin:4px 0 0;font-size:15px}.execution-site-list{display:grid}.execution-site-list article{display:flex;align-items:flex-start;justify-content:space-between;gap:10px;padding:10px 0;border-top:1px solid #edf0ec}.execution-site-list article>div{display:grid;min-width:0;gap:4px}.execution-site-list article strong{color:#405646;font-size:10px}.execution-site-list article small{color:#89958d;font-size:8px;line-height:1.5;overflow-wrap:anywhere}.status-chip{flex:none;padding:5px 7px;border-radius:99px;background:#eef1ed;color:#67766c;font-size:8px}.status-passed,.status-approved{background:#e8f4ea;color:#267346}.status-failed,.status-returned{background:#fff0ec;color:#a34a40}.status-not_checked{background:#f0f2ef;color:#78837b}.execution-summary-row{display:grid;gap:5px;padding:10px;border-radius:8px;background:#f1f6f1;color:#637567;font-size:9px}.execution-exceptions,.execution-flights{display:grid;gap:7px;padding-top:10px;border-top:1px solid #edf0ec}.execution-exceptions>strong,.execution-flights>strong{color:#607366;font-size:9px}.execution-exceptions article,.execution-flights article{display:grid;gap:4px;padding:8px 9px;border-radius:7px;background:#fafbf9}.execution-exceptions article span,.execution-flights article span{color:#526558;font-size:9px;line-height:1.5}.execution-exceptions article small,.execution-flights article small{color:#8b968e;font-size:8px;line-height:1.5}.submission-evidence-grid .empty-state{margin:0}.submission-evidence-grid .empty-state strong{font-size:10px}.submission-evidence-grid .empty-state span{font-size:9px}
@media(max-width:950px){.submission-evidence-grid{grid-template-columns:1fr}.submission-map-panel :deep(.area-task-map-host){height:420px}}
@media(max-width:620px){.submission-context{align-items:flex-start;flex-direction:column}.submission-evidence-grid{gap:10px}.submission-map-panel :deep(.area-task-map-host){height:340px;min-height:300px}.execution-evidence-list{padding:14px}.submission-layout{grid-template-columns:1fr}}
</style>
<style scoped>
.submission-uploaded-media{display:grid;gap:9px;margin:14px 0;padding:12px;border:1px solid #e5eae4;border-radius:9px;background:#fafcf9}
.submission-uploaded-heading{display:flex;justify-content:space-between;gap:10px;color:#53675a;font-size:10px;font-weight:600}
.submission-uploaded-heading span{color:#829087;font-weight:400}
.submission-uploaded-media>small{color:#87938b;font-size:9px;line-height:1.5}
.submission-uploaded-list{display:grid;grid-template-columns:repeat(auto-fill,minmax(145px,1fr));gap:9px}
.submission-uploaded-list figure{display:grid;gap:6px;min-width:0;margin:0;padding:8px;border:1px solid #e5ebe5;border-radius:8px;background:#fff}
.submission-uploaded-list img{width:100%;height:100px;border-radius:5px;object-fit:cover}
.submission-uploaded-list audio{width:100%;min-width:0}
.submission-uploaded-list a{overflow-wrap:anywhere;color:#34724a;font-size:9px;text-decoration:none}
.submission-uploaded-list figure small{color:#829087;font-size:8px}
.submission-media-empty{padding:12px;border-radius:7px;background:#f1f5f1;color:#829087;font-size:9px}
.submission-media-list{display:grid;gap:6px;margin-top:10px;padding:10px;border-radius:8px;background:#f5f8f4}
.submission-media-list strong{color:#52675a;font-size:9px}
.submission-media-list a{overflow-wrap:anywhere;color:#34724a;font-size:9px;text-decoration:none}
.submission-media-list a:hover{text-decoration:underline}
.submission-refresh-button{display:inline-flex;align-items:center;justify-content:center;gap:8px;flex:none;min-height:40px;padding:0 15px;border:1px solid #cbdccd;border-radius:10px;background:linear-gradient(180deg,#fff 0%,#f4f8f3 100%);color:#315f3d;font-size:11px;font-weight:650;box-shadow:0 2px 5px #244a3010;cursor:pointer;transition:background .16s,border-color .16s,box-shadow .16s,transform .16s}
.submission-refresh-button>span{font-size:16px;line-height:1}
.submission-refresh-button:hover:not(:disabled){transform:translateY(-1px);border-color:#9dbda2;background:#edf5ed;box-shadow:0 5px 12px #244a3018}
.submission-refresh-button:active:not(:disabled){transform:translateY(0);box-shadow:0 1px 3px #244a3012}
.submission-refresh-button:focus-visible{outline:3px solid #73a77a55;outline-offset:2px}
.submission-refresh-button:disabled{opacity:.65;cursor:wait}
</style>
