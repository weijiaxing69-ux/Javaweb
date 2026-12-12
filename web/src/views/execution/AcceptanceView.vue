<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getPlanContext, getPlanVersion, getPlanVersions } from '../../api/execution/plan.js'
import { getExecutionProgress, getFieldExceptions, getFlightRecords, getTaskMedia, reviewFieldException } from '../../api/execution/flights.js'
import { acceptTask, getAcceptance, getSubmissions } from '../../api/execution/submission.js'
import { parseGeometry } from '../../utils/coordinates.js'
import AreaTaskMap from './AreaTaskMap.vue'
import MediaAudioPlayer from '../../components/common/MediaAudioPlayer.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const context = ref(null)
const submissions = ref([])
const exceptions = ref([])
const progress = ref(null)
const flights = ref([])
const taskMedia = ref([])
const planVersion = ref(null)
const acceptance = ref(null)
const loading = ref(false)
const saving = ref(false)
const message = ref('')
const messageKind = ref('info')
const reviewTarget = ref(null)
const opinion = ref('')
const selectedSubmissionId = ref('')
const selectedSubmissionIds = ref([])
const filters = reactive({ submissions: 'ALL', exceptions: 'PENDING' })
const submissionPage = ref(1)
const exceptionPage = ref(1)
const evidencePage = ref(1)
const pageSize = 5
const pendingSubmissionCount = computed(() => submissions.value.filter(item => item.status === 'PENDING').length)
const pendingExceptionCount = computed(() => exceptions.value.filter(item => item.status === 'PENDING').length)
const filteredSubmissions = computed(() => filters.submissions === 'ALL' ? submissions.value : submissions.value.filter(item => item.status === filters.submissions))
const filteredExceptions = computed(() => filters.exceptions === 'ALL' ? exceptions.value : exceptions.value.filter(item => item.status === filters.exceptions))
const visibleSubmissions = computed(() => filteredSubmissions.value.slice((submissionPage.value - 1) * pageSize, submissionPage.value * pageSize))
const visibleExceptions = computed(() => filteredExceptions.value.slice((exceptionPage.value - 1) * pageSize, exceptionPage.value * pageSize))
const submissionPageCount = computed(() => Math.max(1, Math.ceil(filteredSubmissions.value.length / pageSize)))
const exceptionPageCount = computed(() => Math.max(1, Math.ceil(filteredExceptions.value.length / pageSize)))
const currentExecutionSubmission = computed(() => submissions.value.find(item => String(item.executionId) === String(progress.value?.executionId)) || null)
const selectedSubmission = computed(() => {
  const selected = submissions.value.find(item => String(item.submissionId) === String(selectedSubmissionId.value)) || null
  if (context.value?.taskStatus === 'RUNNING' && selected && String(selected.executionId) !== String(progress.value?.executionId)) return null
  return selected
})
const latestSubmissionId = computed(() => submissions.value[0]?.submissionId || '')
const canReviewSelected = computed(() => selectedSubmission.value?.status === 'PENDING' && String(selectedSubmission.value.submissionId) === String(latestSubmissionId.value))
const selectedProgress = computed(() => selectedSubmission.value?.executionProgress || progress.value)
const droneSummaryCount = computed(() => currentFlights.value.filter(item => String(item.description || '').trim()).length)
const planSites = computed(() => planVersion.value?.sites || progress.value?.sites || [])
const visiblePlanSites = computed(() => planSites.value.slice((evidencePage.value - 1) * pageSize, evidencePage.value * pageSize))
const evidencePageCount = computed(() => Math.max(1, Math.ceil(planSites.value.length / pageSize)))
const currentFlights = computed(() => flights.value.filter(item => !selectedSubmission.value?.executionId || String(item.executionId) === String(selectedSubmission.value.executionId)))
const selectedExecutionMedia = computed(() => {
  const executionId = selectedSubmission.value?.executionId || progress.value?.executionId
  return taskMedia.value.filter(item => {
    if (item.targetType === 'TASK_SUBMISSION') {
      return selectedSubmission.value && String(item.targetId) === String(selectedSubmission.value.submissionId)
    }
    return executionId && String(item.executionId) === String(executionId)
  })
})
const mapAreaSnapshot = computed(() => planVersion.value?.areaSnapshot || {})
const mapWorkArea = computed(() => parseGeometry(mapAreaSnapshot.value.workAreaBoundary || context.value?.workAreaBoundary || context.value?.boundary))
const mapScope = computed(() => parseGeometry(mapAreaSnapshot.value.scopeBoundary || context.value?.subareaBoundary || context.value?.boundary || context.value?.workAreaBoundary))
const mapTaskBoundary = computed(() => parseGeometry(mapAreaSnapshot.value.taskBoundary || mapAreaSnapshot.value.boundary || context.value?.boundary))
const directPointReadiness = computed(() => {
  const reasons = []
  const required = Number(progress.value?.requiredSiteCount || 0)
  const passed = Number(progress.value?.passedSiteCount || 0)
  if (required < 1) reasons.push('当前计划没有必到走查点。')
  else if (passed < required) reasons.push(`必到点尚未全部核验通过：${passed}/${required}。`)
  if (pendingExceptionCount.value > 0) reasons.push(`仍有 ${pendingExceptionCount.value} 条现场例外待处理。`)
  return { ready: reasons.length === 0, reasons, required, passed }
})
const canOfferDirectAcceptance = computed(() => context.value?.executionMethod === 'GROUND'
  && context.value?.taskStatus === 'RUNNING'
  && !currentExecutionSubmission.value
  && Boolean(progress.value?.executionId)
  && directPointReadiness.value.ready)
const reviewReadiness = computed(() => {
  const item = selectedSubmission.value
  const reasons = []
  const requiredSiteCount = Number(item?.requiredSiteCount ?? progress.value?.requiredSiteCount ?? 0)
  const satisfiedSiteCount = Number(item?.satisfiedSiteCount ?? progress.value?.passedSiteCount ?? 0)
  if (!item && context.value?.executionMethod === 'DRONE') reasons.push('暂无无人机成果提交可验收。')
  if (requiredSiteCount > 0 && satisfiedSiteCount < requiredSiteCount) reasons.push(`必到点已核验或获批 ${satisfiedSiteCount}/${requiredSiteCount}`)
  if (pendingExceptionCount.value > 0) reasons.push(`仍有 ${pendingExceptionCount.value} 条现场例外待处理`)
  if (context.value?.executionMethod === 'DRONE' && item && item.flightCount < 1) reasons.push('无人机成果缺少已登记架次')
  return { ready: reasons.length === 0, reasons }
})

function tell(text, kind = 'info') { message.value = text; messageKind.value = kind }
function formatDate(value) { return value ? new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }).format(new Date(value)) : '—' }
function parseResultSnapshot(value) {
  if (!value) return null
  if (typeof value === 'object') return value
  try { return JSON.parse(value) } catch { return null }
}
function statusLabel(status) { return ({ PENDING: '待处理', APPROVED: '已批准', REJECTED: '未批准', RETURNED: '已退回' })[status] || status || '—' }
function exceptionLabel(type) { return ({ ARRIVAL_BLOCKED: '无法按计划到达', SITE_UNREACHABLE: '样点无法进入', WEATHER: '天气影响', MATERIAL_SHORTAGE: '材料不足', OTHER: '其他情况' })[type] || type }
function mediaSourceLabel(item) {
  if (item.targetType === 'FIELD_EXECUTION_SITE') return `计划点 ${item.sourceLabel || ''}`
  if (item.targetType === 'FLIGHT_RECORD') return `架次 ${item.sourceLabel || ''}`
  return '成果提交附件'
}
function siteName(siteId) { return progress.value?.sites?.find(site => String(site.siteId) === String(siteId))?.name || '未关联具体点位' }
function progressFor(site) { return selectedProgress.value?.sites?.find(item => String(item.siteId) === String(site.siteId)) || progress.value?.sites?.find(item => String(item.siteId) === String(site.siteId)) || site }
function arrivalLabel(result) { return ({ PASSED: '到达通过', FAILED: '核验未通过', NOT_CHECKED: '未核验' })[result] || '未核验' }
function reset() { context.value = null; submissions.value = []; acceptance.value = null; exceptions.value = []; progress.value = null; flights.value = []; taskMedia.value = []; planVersion.value = null; selectedSubmissionId.value = ''; selectedSubmissionIds.value = []; submissionPage.value = 1; exceptionPage.value = 1; evidencePage.value = 1; reviewTarget.value = null; opinion.value = '' }

async function load() {
  const requestedTaskId = taskId.value
  loading.value = true
  try {
    const [nextContext, nextSubmissions, nextExceptions, nextProgress, nextFlights, nextMedia, nextAcceptance, nextVersions] = await Promise.all([
      getPlanContext(requestedTaskId), getSubmissions(requestedTaskId), getFieldExceptions(requestedTaskId), getExecutionProgress(requestedTaskId), getFlightRecords(requestedTaskId), getTaskMedia(requestedTaskId), getAcceptance(requestedTaskId), getPlanVersions(requestedTaskId)
    ])
    if (requestedTaskId !== taskId.value) return
    context.value = nextContext
    exceptions.value = nextExceptions
    progress.value = nextProgress
    flights.value = nextFlights
    taskMedia.value = nextMedia
    acceptance.value = nextAcceptance
    submissions.value = nextSubmissions.map(item => {
      const id = item.id ?? item.submissionId
      const snapshot = parseResultSnapshot(item.resultSnapshot)
      const reviewed = String(nextAcceptance?.submissionId || '') === String(id) ? nextAcceptance : null
      const executionFlights = nextFlights.filter(flight => String(flight.executionId) === String(item.executionId))
      return {
        ...item,
        submissionId: id,
        resultSnapshot: snapshot,
        acceptanceMode: snapshot?.acceptanceMode || '',
        submittedAt: item.createdAt ?? item.submittedAt,
        satisfiedSiteCount: snapshot?.passedSiteCount ?? nextProgress?.passedSiteCount ?? 0,
        requiredSiteCount: snapshot?.requiredSiteCount ?? nextProgress?.requiredSiteCount ?? 0,
        executionProgress: snapshot ? {
          executionId: item.executionId,
          passedSiteCount: snapshot.passedSiteCount ?? 0,
          requiredSiteCount: snapshot.requiredSiteCount ?? 0,
          sites: Array.isArray(snapshot.sites) ? snapshot.sites : []
        } : null,
        flightCount: executionFlights.length,
        opinion: reviewed?.opinion || '',
        reviewedAt: reviewed?.createdAt || ''
      }
    })
    const currentVersion = nextVersions.find(version => String(version.planId) === String(nextContext.currentPlanId)) || nextVersions[0]
    planVersion.value = currentVersion ? await getPlanVersion(requestedTaskId, currentVersion.planId) : null
    if (requestedTaskId !== taskId.value) return
    evidencePage.value = Math.min(evidencePage.value, Math.max(1, Math.ceil((planVersion.value?.sites?.length ?? nextProgress.sites?.length ?? 0) / pageSize)))
    if (!submissions.value.some(item => String(item.submissionId) === String(selectedSubmissionId.value))) {
      selectedSubmissionId.value = String(submissions.value.find(item => item.status === 'PENDING')?.submissionId || submissions.value[0]?.submissionId || '')
    }
    submissionPage.value = Math.min(submissionPage.value, Math.max(1, Math.ceil((filters.submissions === 'ALL' ? nextSubmissions : nextSubmissions.filter(item => item.status === filters.submissions)).length / pageSize)))
    exceptionPage.value = Math.min(exceptionPage.value, Math.max(1, Math.ceil((filters.exceptions === 'ALL' ? nextExceptions : nextExceptions.filter(item => item.status === filters.exceptions)).length / pageSize)))
  } catch (error) { if (requestedTaskId === taskId.value) tell(error.message || '读取验收任务失败。', 'error') }
  finally { if (requestedTaskId === taskId.value) loading.value = false }
}
watch(taskId, () => { reset(); load() }, { immediate: true })

function beginReview(kind, item, decision) {
  if (kind === 'direct' && !canOfferDirectAcceptance.value) {
    return tell(`暂不能验收：${directPointReadiness.value.reasons.join('；') || '任务状态已变化，请刷新后重试。'}`, 'error')
  }
  if (kind === 'submission' && String(item.submissionId) !== String(latestSubmissionId.value)) {
    return tell('大平台按任务处理最新一份提交，请先选择最新提交记录。', 'error')
  }
  if (kind === 'submission' && decision === 'APPROVE' && String(item.submissionId) === String(selectedSubmission.value?.submissionId) && !reviewReadiness.value.ready) {
    return tell(`暂不能通过验收：${reviewReadiness.value.reasons.join('；')}`, 'error')
  }
  reviewTarget.value = { kind, item, decision }
  opinion.value = ''
}
function selectSubmission(item) { selectedSubmissionId.value = String(item.submissionId) }
function changeSubmissionFilter() { submissionPage.value = 1; selectedSubmissionIds.value = []; selectedSubmissionId.value = String(filteredSubmissions.value[0]?.submissionId || '') }
function changeExceptionFilter() { exceptionPage.value = 1 }
function toggleSubmission(id) {
  const key = String(id)
  selectedSubmissionIds.value = selectedSubmissionIds.value.includes(key)
    ? selectedSubmissionIds.value.filter(value => value !== key)
    : [...selectedSubmissionIds.value, key]
}
function toggleVisibleSubmissions(checked) {
  const visibleIds = visibleSubmissions.value.map(item => String(item.submissionId))
  selectedSubmissionIds.value = checked
    ? [...new Set([...selectedSubmissionIds.value, ...visibleIds])]
    : selectedSubmissionIds.value.filter(id => !visibleIds.includes(id))
}
function exportSelectedSubmissions() {
  const rows = [['任务编号', '提交次数', '状态', '必到点已完成', '架次', '现场总结', '验收意见', '提交时间']]
  submissions.value.filter(item => selectedSubmissionIds.value.includes(String(item.submissionId))).forEach(item => rows.push([
    context.value?.taskNo || taskId.value, item.submissionNo, statusLabel(item.status),
    `${item.satisfiedSiteCount}/${item.requiredSiteCount}`, item.flightCount, item.summary, item.opinion || '', formatDate(item.submittedAt)
  ]))
  const csv = '\uFEFF' + rows.map(row => row.map(value => `"${String(value ?? '').replaceAll('"', '""')}"`).join(',')).join('\r\n')
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = `森知成果验收-${context.value?.taskNo || taskId.value}.csv`
  document.body.append(link); link.click(); link.remove(); window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}
function coordinateLabel(site) {
  const geometry = parseGeometry(site.geometry)
  if (geometry?.type !== 'Point' || !Array.isArray(geometry.coordinates)) return site.siteType === 'LINE' ? `样线 · ${geometry?.coordinates?.length || 0} 个节点` : '计划坐标未设置'
  return geometry.coordinates.map(value => Number(value).toFixed(6)).join(', ')
}
function closeReview() { if (!saving.value) { reviewTarget.value = null; opinion.value = '' } }
async function confirmReview() {
  if (!reviewTarget.value || !opinion.value.trim()) return tell('请填写处理意见。', 'error')
  saving.value = true
  try {
    if (reviewTarget.value.kind === 'submission' || reviewTarget.value.kind === 'direct') {
      await acceptTask(taskId.value, reviewTarget.value.decision === 'APPROVE' ? 'APPROVE' : 'RETURN', opinion.value.trim())
      const direct = reviewTarget.value.kind === 'direct'
      tell(reviewTarget.value.decision === 'APPROVE'
        ? (direct ? '点位验收已通过，任务已完成。' : '成果验收已通过。')
        : '成果已退回执行人员。', 'success')
    } else {
      await reviewFieldException(taskId.value, reviewTarget.value.item.exceptionId, { decision: reviewTarget.value.decision, reviewNote: opinion.value.trim() })
      tell(reviewTarget.value.decision === 'APPROVED' ? '现场例外已批准。' : '现场例外未获批准。', 'success')
    }
    reviewTarget.value = null
    opinion.value = ''
    await load()
  } catch (error) { tell(error.message || '保存处理结果失败。', 'error') }
  finally { saving.value = false }
}
</script>

<template>
  <div class="page-stack acceptance-page">
    <header class="view-heading"><div><RouterLink class="back-link" to="/workbench/tasks">← 返回平台任务列表</RouterLink><span class="eyebrow">单位管理者 · {{ context?.taskNo || '调查任务' }}</span><h1>计划执行对照与成果验收</h1><p>依据发布计划检查空间范围、点位核验、架次记录和现场例外；处理意见会保留在提交历史中。</p></div><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '刷新中…' : '刷新验收数据' }}</button></header>
    <p v-if="message" class="feedback-banner" :class="`feedback-${messageKind}`" role="status">{{ message }}</p>
    <section v-if="context" class="acceptance-context surface-card"><div class="context-main"><span class="eyebrow">{{ context.projectName || '调查项目' }}</span><strong>{{ context.taskNo }} · {{ context.workAreaName || '未命名作业区' }}<template v-if="context.subareaName"> / {{ context.subareaCode }} {{ context.subareaName }}</template></strong><small>{{ context.executionMethod === 'DRONE' ? '无人机巡查' : '地面走查' }} · 计划快照 V{{ planVersion?.versionNo || '—' }} · {{ statusLabel(context.taskStatus) }}</small></div><div class="context-meta"><span>计划执行 {{ formatDate(context.startsAt) }} 至 {{ formatDate(context.endsAt) }}</span><span v-if="context.executionMethod === 'DRONE'">无人机架次 {{ currentFlights.length }} 条 · 现场总结 {{ droneSummaryCount }} 条</span><span v-else>待验收 {{ pendingSubmissionCount }} 份 · 待处理例外 {{ pendingExceptionCount }} 条</span></div></section>
    <div v-if="context" class="acceptance-stats"><article class="surface-card"><span>{{ context.executionMethod === 'DRONE' ? '计划样线' : '必到点核验' }}</span><strong v-if="context.executionMethod === 'DRONE'">{{ planSites.length }}</strong><strong v-else>{{ selectedProgress?.passedSiteCount ?? 0 }}<small>/{{ selectedProgress?.requiredSiteCount ?? 0 }}</small></strong><small>{{ context.executionMethod === 'DRONE' ? '按已发布计划版本核对' : '所选提交对应的执行进度' }}</small></article><article class="surface-card"><span>执行架次</span><strong>{{ currentFlights.length }}</strong><small>{{ context.executionMethod === 'DRONE' ? '无人机已登记架次' : '当前执行记录' }}</small></article><article class="surface-card"><span>{{ context.executionMethod === 'DRONE' ? '现场总结' : '成果提交历史' }}</span><strong>{{ context.executionMethod === 'DRONE' ? droneSummaryCount : submissions.length }}</strong><small>{{ context.executionMethod === 'DRONE' ? '已填写架次说明' : `${pendingExceptionCount} 条现场情况等待处理` }}</small></article></div>

    <div v-if="context" class="acceptance-evidence-grid">
      <section class="evidence-map-panel"><AreaTaskMap :work-area-boundary="mapWorkArea" :scope-boundary="mapScope" :task-boundary="mapTaskBoundary" :sites="planSites" :task-label="`${context.taskNo} · 第 ${planVersion?.versionNo || '—'} 版计划`" /><div class="map-evidence-note"><strong>空间核对</strong><span>地图显示已发布任务快照中的作业区、分区、任务范围和计划点/样线。点位表同时列出核验判定、距离、精度结果与时间。</span></div></section>
      <section class="surface-card selected-review-panel">
        <div class="panel-heading"><div><span class="eyebrow">验收对象</span><h2>{{ selectedSubmission ? (selectedSubmission.acceptanceMode === 'DIRECT_POINT_CHECK' ? '点位直接验收记录' : `第 ${selectedSubmission.submissionNo} 次成果提交`) : canOfferDirectAcceptance ? '点位已达标，可以直接验收' : selectedExecutionMedia.length ? '媒体已收到，等待提交成果' : '等待执行人员提交成果' }}</h2></div><span v-if="selectedSubmission" class="status-chip" :class="`status-${selectedSubmission.status?.toLowerCase()}`">{{ statusLabel(selectedSubmission.status) }}</span></div>
        <template v-if="selectedSubmission">
          <p class="selected-submitted-at">{{ selectedSubmission.acceptanceMode === 'DIRECT_POINT_CHECK' ? '负责人直接验收于' : '提交于' }} {{ formatDate(selectedSubmission.submittedAt) }} · 执行批次 {{ selectedSubmission.executionId }}</p>
          <div class="summary-review"><span>现场总结</span><p>{{ selectedSubmission.summary }}</p></div>
          <div class="review-checks"><strong>验收检查</strong><div><span>必到点</span><b>{{ selectedProgress?.passedSiteCount ?? 0 }}/{{ selectedProgress?.requiredSiteCount ?? 0 }} 已核验或获批</b></div><div><span>现场例外</span><b>{{ pendingExceptionCount ? `${pendingExceptionCount} 条待处理` : '待处理项为 0' }}</b></div><div><span>无人机架次</span><b>{{ currentFlights.length }} 条记录</b></div><p v-if="reviewReadiness.reasons.length" class="review-blocked">{{ reviewReadiness.reasons.join('；') }}</p><p v-else class="review-ready">当前数据满足基本验收条件。</p></div>
          <div v-if="selectedSubmission.opinion" class="saved-opinion"><small>历史验收意见</small><p>{{ selectedSubmission.opinion }}</p></div>
          <div v-if="canReviewSelected && context.executionMethod !== 'DRONE'" class="review-actions"><button class="approve-button" :disabled="!reviewReadiness.ready" :title="reviewReadiness.ready ? '' : reviewReadiness.reasons.join('；')" @click="beginReview('submission', selectedSubmission, 'APPROVE')">验收通过并标记任务完成</button><button class="return-button" @click="beginReview('submission', selectedSubmission, 'RETURN')">退回补正</button></div><p v-else-if="context.executionMethod !== 'DRONE' && selectedSubmission.status === 'PENDING'" class="review-blocked">平台验收接口处理最新提交，请在提交历史中选择最新一条。</p>
        </template>
        <div v-if="!selectedSubmission" class="empty-state"><strong>{{ selectedExecutionMedia.length ? `已收到 ${selectedExecutionMedia.length} 个媒体文件，文件列表显示在下方` : '还没有成果提交记录' }}</strong><span v-if="context.executionMethod === 'DRONE'">架次与现场总结显示在下方。执行人员完成记录后，在无人机架次页点击“提交成果待验收”；任务进入待验收状态后，你就可以在这里审核。</span><span v-else>地面任务也可以在必到点全部核验通过后直接验收；媒体文件用于留档，不作为完成任务的前置条件。</span></div>
        <section v-if="context.executionMethod === 'GROUND' && context.taskStatus === 'RUNNING' && !currentExecutionSubmission" class="direct-acceptance">
          <div><strong>点位验收</strong><span>无需上传媒体，必到点全部核验通过且没有待处理例外即可完成任务。</span></div>
          <p v-if="directPointReadiness.reasons.length" class="review-blocked">{{ directPointReadiness.reasons.join('；') }}</p>
          <p v-else class="review-ready">必到点已核验 {{ directPointReadiness.passed }}/{{ directPointReadiness.required }}，可以验收完成。</p>
          <div v-if="canOfferDirectAcceptance" class="review-actions"><button class="approve-button" @click="beginReview('direct', null, 'APPROVE')">验收通过并标记任务完成</button></div>
        </section>
        <section v-if="selectedExecutionMedia.length" class="review-media-section">
          <div class="review-media-heading"><div><strong>本次执行的照片与音频</strong><small>按样点或架次关联，可直接查看原始文件</small></div><span>{{ selectedExecutionMedia.length }} 个文件</span></div>
          <div class="review-media-grid">
            <article v-for="media in selectedExecutionMedia" :key="media.fileId" class="review-media-item">
              <img v-if="media.mimeType?.startsWith('image/')" :src="media.contentUrl" :alt="media.originalName" />
              <MediaAudioPlayer v-else-if="media.mimeType?.startsWith('audio/')" :src="media.contentUrl" :label="media.originalName" />
              <div v-else class="review-media-file">FILE</div>
              <div class="review-media-meta"><strong>{{ media.originalName }}</strong><small>{{ mediaSourceLabel(media) }} · {{ media.mimeType?.startsWith('audio/') ? '音频' : '照片' }}</small><a :href="media.contentUrl" target="_blank" rel="noopener">打开原文件 ↗</a></div>
            </article>
          </div>
        </section>
        <div v-else-if="selectedSubmission" class="review-media-empty">本次执行还没有上传照片或音频。</div>
      </section>
    </div>

    <section v-if="context" class="surface-card site-evidence-panel"><div class="panel-heading"><div><span class="eyebrow">PLAN VS FIELD</span><h2>点位与执行证据</h2></div><span class="record-count">{{ planSites.length }} 项计划内容</span></div><div class="table-scroll"><table class="evidence-table"><thead><tr><th>计划项</th><th>计划坐标 · WGS84</th><th>计划材料要求</th><th>实际执行核验</th><th>结果</th></tr></thead><tbody><tr v-for="site in visiblePlanSites" :key="site.siteId || site.code"><td><strong>{{ site.code }} · {{ site.name }}</strong><small>{{ site.siteType === 'LINE' ? '无人机/地面样线' : site.mustVisit ? '必到样点' : '非必到样点' }}</small></td><td class="coordinate-cell">{{ coordinateLabel(site) }}</td><td>照片 {{ site.minPhotos ?? 0 }} 张 · 音频 {{ site.minAudio ?? 0 }} 条</td><td><template v-if="site.siteType === 'POINT'"><span>{{ progressFor(site)?.lastDistanceM != null ? `距计划点 ${progressFor(site).lastDistanceM} 米` : '尚无核验距离' }}</span><small v-if="progressFor(site)?.lastCheckedAt">{{ formatDate(progressFor(site).lastCheckedAt) }} · 精度{{ progressFor(site).lastAccuracyOk ? '符合' : '未符合' }}</small></template><span v-else>按已发布样线执行</span></td><td><span class="status-chip" :class="`status-${(progressFor(site)?.arrivalResult || 'not_checked').toLowerCase()}`">{{ site.siteType === 'LINE' ? '计划样线' : arrivalLabel(progressFor(site)?.arrivalResult) }}</span></td></tr><tr v-if="!planSites.length"><td colspan="5" class="table-empty">当前任务没有可读取的计划点位。</td></tr></tbody></table></div><footer class="pager"><span>第 {{ evidencePage }} / {{ evidencePageCount }} 页 · 每页 {{ pageSize }} 项</span><div><button :disabled="evidencePage <= 1" @click="evidencePage--">上一页</button><button :disabled="evidencePage >= evidencePageCount" @click="evidencePage++">下一页</button></div></footer><p class="table-footnote">计划坐标系为 WGS84；当前执行进度提供到达结果、距离、精度判定和核验时间。</p></section>

    <div v-if="context" class="review-columns" :class="{ 'drone-review-columns': context.executionMethod === 'DRONE' }">
      <section v-if="context.executionMethod !== 'DRONE'" class="surface-card review-section"><div class="review-section-head"><div><span class="eyebrow">成果闭环 · 历史留痕</span><h2>成果提交记录</h2></div><select v-model="filters.submissions" class="filter-select" @change="changeSubmissionFilter"><option value="PENDING">待验收</option><option value="RETURNED">需补正/已退回</option><option value="APPROVED">已通过</option><option value="ALL">全部记录</option></select></div>
        <div class="selection-toolbar"><label><input type="checkbox" :checked="visibleSubmissions.length > 0 && visibleSubmissions.every(item => selectedSubmissionIds.includes(String(item.submissionId)))" @change="toggleVisibleSubmissions($event.target.checked)" />选中本页</label><span>已选 {{ selectedSubmissionIds.length }} 份</span><button type="button" class="text-button" :disabled="!selectedSubmissionIds.length" @click="exportSelectedSubmissions">导出已选</button></div>
        <div v-if="visibleSubmissions.length" class="submission-history-table-wrap"><table class="submission-history-table"><thead><tr><th></th><th>提交</th><th>必到点</th><th>架次</th><th>状态</th><th></th></tr></thead><tbody><tr v-for="item in visibleSubmissions" :key="item.submissionId" :class="{ 'submission-row-active': String(item.submissionId) === String(selectedSubmission?.submissionId) }"><td><input type="checkbox" :checked="selectedSubmissionIds.includes(String(item.submissionId))" @change="toggleSubmission(item.submissionId)" /></td><td><button class="submission-link" @click="selectSubmission(item)"><strong>{{ item.acceptanceMode === 'DIRECT_POINT_CHECK' ? '点位直接验收' : `第 ${item.submissionNo} 次` }}</strong><small>{{ formatDate(item.submittedAt) }}</small></button></td><td>{{ item.satisfiedSiteCount }}/{{ item.requiredSiteCount }}</td><td>{{ item.flightCount }}</td><td><span class="status-chip" :class="`status-${item.status?.toLowerCase()}`">{{ statusLabel(item.status) }}</span></td><td><button class="text-button" @click="selectSubmission(item)">查看</button></td></tr></tbody></table></div><div v-else class="empty-state"><strong>没有匹配的成果提交</strong><span>此处保留每次退回和再次提交的历史。</span></div>
        <footer class="pager"><span>共 {{ filteredSubmissions.length }} 条 · 第 {{ submissionPage }} / {{ submissionPageCount }} 页</span><div><button :disabled="submissionPage <= 1" @click="submissionPage--">上一页</button><button :disabled="submissionPage >= submissionPageCount" @click="submissionPage++">下一页</button></div></footer>
      </section>

      <section class="surface-card review-section"><div class="review-section-head"><div><span class="eyebrow">EXCEPTION REVIEW</span><h2>现场例外处理</h2></div><select v-model="filters.exceptions" class="filter-select" @change="changeExceptionFilter"><option value="PENDING">待处理</option><option value="APPROVED">已批准</option><option value="REJECTED">未批准</option><option value="ALL">全部记录</option></select></div>
        <div v-if="visibleExceptions.length" class="review-list"><article v-for="item in visibleExceptions" :key="item.exceptionId" class="review-item"><div class="review-item-heading"><div><strong>{{ exceptionLabel(item.exceptionType) }} · {{ siteName(item.siteId) }}</strong><small>{{ formatDate(item.createdAt) }}</small></div><span class="status-chip" :class="`status-${item.status?.toLowerCase()}`">{{ statusLabel(item.status) }}</span></div><div class="exception-site"><span v-if="item.waiveArrival">申请免除到达</span><span v-if="item.waiveMaterial"> · 申请免除材料</span><span v-if="item.positionId"> · 已关联定位证据</span></div><p class="review-summary">{{ item.reason }}</p><div v-if="item.reviewNote" class="saved-opinion"><small>负责人处理意见</small><p>{{ item.reviewNote }}</p></div><div v-if="item.status === 'PENDING'" class="review-actions"><button class="approve-button" @click="beginReview('exception', item, 'APPROVED')">批准例外</button><button class="return-button" @click="beginReview('exception', item, 'REJECTED')">不予批准</button></div></article></div><div v-else class="empty-state"><strong>当前页没有现场例外</strong><span>处理结果和负责人意见会保留在记录中。</span></div>
        <footer class="pager"><span>共 {{ filteredExceptions.length }} 条 · 第 {{ exceptionPage }} / {{ exceptionPageCount }} 页</span><div><button :disabled="exceptionPage <= 1" @click="exceptionPage--">上一页</button><button :disabled="exceptionPage >= exceptionPageCount" @click="exceptionPage++">下一页</button></div></footer>
      </section>
    </div>

    <section v-if="context && context.executionMethod === 'DRONE'" class="surface-card flight-evidence-panel"><div class="panel-heading"><div><span class="eyebrow">DRONE FLIGHT LOG</span><h2>无人机架次与现场总结</h2></div><span class="record-count">{{ currentFlights.length }} 架次</span></div><div v-if="currentFlights.length" class="flight-evidence-list"><article v-for="flight in currentFlights" :key="flight.flightId"><span class="flight-number">{{ flight.flightNo }}</span><div><strong>{{ formatDate(flight.startedAt) }} → {{ formatDate(flight.endedAt) }}</strong><p>{{ flight.description }}</p><small v-if="flight.exceptionNote">异常：{{ flight.exceptionNote }}</small></div></article></div><div v-else class="empty-state"><strong>暂无架次记录</strong><span>执行人员完成飞行并登记架次后，这里会显示现场总结。</span></div><div class="drone-review-actions"><div><strong>{{ canReviewSelected ? (reviewReadiness.ready ? '验收条件已满足' : '验收条件尚未满足') : '等待最新成果提交' }}</strong><small v-if="canReviewSelected && reviewReadiness.reasons.length">{{ reviewReadiness.reasons.join('；') }}</small><small v-else-if="canReviewSelected">核对架次、现场总结及关联媒体后，可完成验收。</small><small v-else>执行人员提交成果待验收后，可在此通过验收或退回补正。</small></div><div><button class="approve-button" :disabled="!canReviewSelected || !reviewReadiness.ready" :title="reviewReadiness.reasons.join('；')" @click="beginReview('submission', selectedSubmission, 'APPROVE')">{{ canReviewSelected ? '验收通过并完成任务' : '等待提交后验收' }}</button><button class="return-button" :disabled="!canReviewSelected" @click="beginReview('submission', selectedSubmission, 'RETURN')">退回补正</button></div></div></section>

    <div v-if="reviewTarget" class="modal-backdrop" @click.self="closeReview" @keydown.esc="closeReview"><section class="review-modal" role="dialog" aria-modal="true" aria-labelledby="review-modal-title"><button class="modal-close" type="button" aria-label="关闭" @click="closeReview"><svg viewBox="0 0 20 20" fill="none" aria-hidden="true"><path d="m5 5 10 10M15 5 5 15" /></svg></button><span class="eyebrow">负责人处理</span><h2 id="review-modal-title">{{ reviewTarget.kind === 'direct' ? '确认点位并完成任务' : reviewTarget.kind === 'submission' ? (reviewTarget.decision === 'APPROVE' ? '验收通过并完成任务' : '退回成果修改') : (reviewTarget.decision === 'APPROVED' ? '批准现场申请' : '不予批准现场申请') }}</h2><p class="modal-summary">{{ reviewTarget.kind === 'direct' ? `必到点已核验 ${directPointReadiness.passed}/${directPointReadiness.required}，当前没有待处理例外。` : reviewTarget.kind === 'submission' ? reviewTarget.item.summary : reviewTarget.item.reason }}</p><p v-if="(reviewTarget.kind === 'submission' || reviewTarget.kind === 'direct') && reviewTarget.decision === 'APPROVE'" class="completion-note">确认后任务状态会更新为“已完成”，并保存本次验收意见。</p><label class="field-label">处理意见<textarea v-model.trim="opinion" class="form-control" rows="4" maxlength="4000" required :placeholder="reviewTarget.decision === 'RETURN' || reviewTarget.decision === 'REJECTED' ? '请说明需要补充或调整的内容' : '填写验收依据或处理说明'" /></label><div class="modal-actions"><button class="secondary-button" :disabled="saving" @click="closeReview">取消</button><button class="primary-button" :disabled="saving || !opinion.trim()" @click="confirmReview">{{ saving ? '正在保存…' : reviewTarget.decision === 'APPROVE' ? '确认通过并完成任务' : reviewTarget.decision === 'RETURN' ? '确认退回补正' : reviewTarget.decision === 'APPROVED' ? '确认批准例外' : '确认不予批准' }}</button></div></section></div>
  </div>
</template>

<style scoped>
.view-heading,.review-section-head,.review-item-heading,.review-actions,.modal-actions{display:flex;align-items:center;justify-content:space-between;gap:12px}.view-heading{align-items:flex-end}.view-heading h1{margin:4px 0}.view-heading p{margin:5px 0 0;color:#819087;font-size:11px}.acceptance-stats{display:grid;grid-template-columns:repeat(3,1fr);gap:13px}.acceptance-stats article{display:grid;gap:4px;padding:14px 17px;border:1px solid #e5eae4;border-radius:12px;background:#fff}.acceptance-stats span{color:#7d8980;font-size:10px}.acceptance-stats strong{font-size:22px}.acceptance-stats small{color:#9aa49c;font-size:9px}.review-columns{display:grid;grid-template-columns:1fr 1fr;align-items:start;gap:14px}.review-section{min-height:350px;padding:18px;border:1px solid #e5eae4;border-radius:14px;background:#fff}.review-section-head{align-items:flex-end}.review-section-head h2{margin:4px 0 0;font-size:16px}.filter-select{padding:7px 8px;border:1px solid #dde5dc;border-radius:7px;background:#fff;color:#68776d;font-size:9px}.review-list{display:grid;gap:10px;margin-top:15px}.review-item{padding:13px;border:1px solid #edf0ec;border-radius:11px;background:#fcfdfb}.review-item-heading>div{display:grid;gap:3px}.review-item-heading strong{font-size:11px}.review-item-heading small{color:#929d95;font-size:9px}.status-chip{padding:5px 8px;border-radius:99px;background:#eef1ed;color:#67766c;font-size:9px}.status-pending{background:#fff3dd;color:#986319}.status-returned,.status-rejected{background:#fff0ec;color:#a34a40}.status-approved{background:#e8f4ea;color:#267346}.review-summary{margin:10px 0;color:#54665a;font-size:10px;line-height:1.7;white-space:pre-wrap}.review-metrics{display:flex;flex-wrap:wrap;gap:6px}.review-metrics span,.exception-site{padding:5px 7px;border-radius:6px;background:#f1f5f0;color:#748178;font-size:9px}.exception-site{margin-top:10px}.saved-opinion{margin-top:10px;padding:9px;border-left:2px solid #5b9568;border-radius:0 7px 7px 0;background:#f0f6f0}.saved-opinion small{color:#819086;font-size:9px}.saved-opinion p{margin:4px 0 0;color:#45594a;font-size:10px}.review-actions{justify-content:flex-start;margin-top:12px}.approve-button,.return-button{padding:8px 11px;border-radius:7px;font-size:10px;font-weight:600}.approve-button{background:#267248;color:#fff}.return-button{border:1px solid #ead7cc;background:#fff7f2;color:#985342}.empty-state{display:grid;gap:4px;margin-top:15px;padding:17px;border:1px dashed #dce5dc;border-radius:11px;background:#fafcf9;color:#324b3b}.empty-state strong{font-size:11px}.empty-state span{color:#859188;font-size:10px}.feedback-banner{margin:0;padding:11px 13px;border-radius:9px;background:#eef4ef;color:#597260;font-size:11px}.feedback-error{background:#fff0ec;color:#a1473c}.feedback-success{background:#eaf5ec;color:#2f7549}.modal-backdrop{position:fixed;z-index:50;inset:0;display:grid;place-items:center;padding:18px;background:#14251bbb;backdrop-filter:blur(4px)}.review-modal{position:relative;width:min(100%,480px);padding:25px;border:1px solid #e5ebe4;border-radius:16px;background:#fff;box-shadow:0 25px 80px #0003}.review-modal h2{margin:6px 0;font-size:20px}.modal-summary{max-height:110px;overflow:auto;margin:12px 0;color:#748178;font-size:11px;line-height:1.7;white-space:pre-wrap}.modal-close{position:absolute;top:14px;right:15px;width:28px;height:28px;border-radius:8px;background:#f1f4f0;color:#78857c;font-size:20px}.field-label{display:grid;gap:7px;color:#64736a;font-size:10px;font-weight:600}.form-control{width:100%;padding:10px;border:1px solid #dce4dc;border-radius:8px;outline:none;font-size:11px;resize:vertical}.form-control:focus{border-color:#6caa82;box-shadow:0 0 0 3px #4e9c6920}.modal-actions{justify-content:flex-end;margin-top:16px}.secondary-button{padding:9px 13px;border:1px solid #d9e3da;border-radius:8px;background:#fff;color:#456b51;font-size:11px}.primary-button{padding:9px 13px;border-radius:8px;background:#267248;color:#fff;font-size:11px;font-weight:600}@media(max-width:900px){.review-columns{grid-template-columns:1fr}}@media(max-width:540px){.view-heading{align-items:flex-start;flex-direction:column}.acceptance-stats{grid-template-columns:1fr}.acceptance-stats article{grid-template-columns:1fr auto;align-items:center}.acceptance-stats small{grid-column:1/-1}.review-section-head{align-items:flex-start;flex-direction:column}.review-item-heading{align-items:flex-start;flex-direction:column}}
</style>

<style scoped>
.acceptance-page{align-content:start}.acceptance-context{display:flex;align-items:center;justify-content:space-between;gap:20px;padding:15px 18px;border:1px solid #e5eae4;border-radius:12px;background:#fff}.context-main{display:grid;gap:4px;min-width:0}.context-main>strong{color:#354d3a;font-size:13px}.context-main>small,.context-meta{color:#839087;font-size:10px}.context-meta{display:grid;gap:6px;text-align:right}.acceptance-stats article{min-width:0}.acceptance-stats article>strong{font-variant-numeric:tabular-nums}.acceptance-stats article>strong small{margin-left:3px;color:#8d9990;font-size:12px;font-weight:500}.acceptance-evidence-grid{display:grid;grid-template-columns:minmax(0,1.15fr) minmax(370px,.85fr);align-items:start;gap:14px}.evidence-map-panel{display:grid;gap:9px;min-width:0}.evidence-map-panel :deep(.area-task-map-card){padding:15px}.evidence-map-panel :deep(.area-task-map-host){height:clamp(390px,48vh,540px);min-height:370px}.map-evidence-note{display:grid;gap:4px;padding:11px 13px;border:1px solid #e5eae4;border-radius:9px;background:#fff}.map-evidence-note strong{color:#4a6750;font-size:10px}.map-evidence-note span{color:#849087;font-size:9px;line-height:1.6}.selected-review-panel,.site-evidence-panel,.flight-evidence-panel{min-width:0;padding:18px;border:1px solid #e5eae4;border-radius:14px;background:#fff}.selected-review-panel{display:grid;gap:12px}.panel-heading{display:flex;align-items:center;justify-content:space-between;gap:12px}.panel-heading h2{margin:4px 0 0;font-size:15px}.panel-heading .eyebrow{color:#7d8b80;font-size:9px;font-weight:700;letter-spacing:.08em}.selected-submitted-at{margin:-5px 0 0;color:#89958d;font-size:9px}.summary-review{padding:12px;border-radius:9px;background:#f8faf7}.summary-review>span,.review-checks>strong{color:#59705f;font-size:10px;font-weight:700}.summary-review p{margin:7px 0 0;color:#45594b;font-size:11px;line-height:1.7;white-space:pre-wrap}.review-checks{display:grid;gap:8px}.review-checks>div{display:flex;justify-content:space-between;gap:12px;padding-bottom:7px;border-bottom:1px solid #edf0ec;font-size:9px}.review-checks>div span{color:#89958d}.review-checks>div b{color:#506654;font-weight:600;text-align:right}.review-blocked,.review-ready{margin:0;padding:10px;border-radius:8px;font-size:9px;line-height:1.6}.review-blocked{background:#fff3e5;color:#996326}.review-ready{background:#edf7ef;color:#327248}.selected-review-panel .review-actions{padding-top:2px}.approve-button:disabled{opacity:.45;cursor:not-allowed}.site-evidence-panel{display:grid;gap:4px}.record-count{padding:6px 9px;border-radius:8px;background:#eef4ef;color:#54765d;font-size:9px}.table-scroll{overflow:auto}.evidence-table,.submission-history-table{width:100%;border-collapse:collapse;text-align:left}.evidence-table{min-width:900px}.evidence-table th,.submission-history-table th{padding:10px;background:#edf3e9;color:#49624f;font-size:9px;font-weight:700}.evidence-table td,.submission-history-table td{padding:10px;border-bottom:1px solid #edf0ec;color:#5d6b61;font-size:9px;vertical-align:top}.evidence-table tr:last-child td,.submission-history-table tr:last-child td{border-bottom:0}.evidence-table td strong,.evidence-table td small{display:block}.evidence-table td strong{color:#344a39;font-size:10px}.evidence-table td small{margin-top:4px;color:#89958d;font-size:8px}.evidence-table .coordinate-cell{font-variant-numeric:tabular-nums;white-space:nowrap}.table-footnote{margin:5px 0 0;color:#929d95;font-size:8px}.table-empty{text-align:center!important;color:#929d95!important}.review-columns{grid-template-columns:minmax(0,1fr) minmax(0,1fr)}.review-section{min-width:0}.selection-toolbar{display:flex;align-items:center;gap:12px;margin-top:12px;padding:8px 9px;border-radius:8px;background:#f7f9f6;color:#78867c;font-size:9px}.selection-toolbar label{display:flex;align-items:center;gap:6px}.selection-toolbar span{flex:1}.text-button{padding:5px 7px;border:0;background:transparent;color:#34734a;font-size:9px;cursor:pointer}.text-button:disabled{opacity:.4;cursor:default}.submission-history-table-wrap{overflow:auto}.submission-history-table{min-width:490px}.submission-history-table input{accent-color:#34734a}.submission-row-active{background:#f3f8f2}.submission-link{display:grid;gap:4px;padding:0;border:0;background:transparent;text-align:left;cursor:pointer}.submission-link strong{color:#3b6345;font-size:10px}.submission-link small{color:#929d95;font-size:8px}.pager{display:flex;align-items:center;justify-content:space-between;gap:8px;margin-top:10px;color:#8b968e;font-size:9px}.pager>div{display:flex;gap:5px}.pager button{padding:6px 8px;border:1px solid #dce5dc;border-radius:6px;background:#fff;color:#4e6955;font-size:9px}.pager button:disabled{opacity:.4}.flight-evidence-panel{display:grid;gap:12px}.flight-evidence-list{display:grid}.flight-evidence-list article{display:flex;align-items:flex-start;gap:12px;padding:11px 0;border-top:1px solid #edf0ec}.flight-number{flex:none;padding:6px 9px;border-radius:7px;background:#eaf3ed;color:#34724a;font-size:10px;font-weight:700}.flight-evidence-list article>div{display:grid;gap:5px}.flight-evidence-list strong{color:#4b5e50;font-size:10px}.flight-evidence-list p{margin:0;color:#58695d;font-size:10px;line-height:1.6;white-space:pre-wrap}.flight-evidence-list small{color:#9c6746;font-size:9px}.status-not_checked{background:#f0f2ef;color:#77837a}.status-failed{background:#fff0ec;color:#a34a40}
@media(max-width:1100px){.acceptance-evidence-grid{grid-template-columns:1fr}.evidence-map-panel :deep(.area-task-map-host){height:420px}.review-columns{grid-template-columns:1fr}}
@media(max-width:640px){.acceptance-context{align-items:flex-start;flex-direction:column}.context-meta{text-align:left}.acceptance-stats{grid-template-columns:1fr}.acceptance-evidence-grid{gap:10px}.selected-review-panel,.site-evidence-panel,.flight-evidence-panel,.review-section{padding:14px}.evidence-map-panel :deep(.area-task-map-host){height:340px;min-height:300px}.review-section-head{align-items:flex-start;flex-direction:column}.selection-toolbar{flex-wrap:wrap}.pager{align-items:flex-start;flex-direction:column}}
.review-media-section{display:grid;gap:10px;padding:12px;border:1px solid #e3ebe3;border-radius:10px;background:#fbfdfb}
.review-media-heading{display:flex;align-items:center;justify-content:space-between;gap:10px}
.review-media-heading>div{display:grid;gap:3px}
.review-media-heading strong{color:#3e5c45;font-size:10px}
.review-media-heading small{color:#87948a;font-size:9px}
.review-media-heading>span{flex:none;padding:5px 8px;border-radius:99px;background:#eaf3eb;color:#48704f;font-size:9px}
.review-media-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(190px,1fr));gap:9px}
.review-media-item{display:grid;align-content:start;overflow:hidden;min-width:0;border:1px solid #e4eae3;border-radius:9px;background:#fff}
.review-media-item>img{display:block;width:100%;height:130px;object-fit:cover;background:#f1f5f0}
.review-media-item :deep(.media-audio-player){margin:9px}
.review-media-meta{display:grid;gap:5px;padding:9px}
.review-media-meta strong{overflow-wrap:anywhere;color:#435a48;font-size:9px}
.review-media-meta small{color:#89958d;font-size:8px}
.review-media-meta a{color:#34724a;font-size:9px;text-decoration:none}
.review-media-meta a:hover{text-decoration:underline}
.review-media-file{display:grid;min-height:65px;place-items:center;background:#f2f6f2;color:#728378;font-size:11px;font-weight:700;letter-spacing:.08em}
.review-media-empty{padding:10px;border:1px dashed #dce5dc;border-radius:8px;color:#829087;font-size:9px}
.completion-note{margin:0;padding:10px;border-radius:8px;background:#edf7ef;color:#317148;font-size:10px;line-height:1.6}
.direct-acceptance{display:grid;gap:9px;margin-top:12px;padding:13px;border:1px solid #dce9de;border-radius:11px;background:#f8fbf8}
.direct-acceptance>div:first-child{display:grid;gap:3px}
.direct-acceptance>div:first-child strong{color:#345c40;font-size:11px}
.direct-acceptance>div:first-child span{color:#7b897f;font-size:9px;line-height:1.6}
.direct-acceptance .review-actions{margin-top:0}
@media(max-width:540px){.review-media-grid{grid-template-columns:1fr}.review-media-heading{align-items:flex-start}}
.modal-close{display:grid;place-items:center;width:32px;height:32px;padding:0;border:1px solid #e0e8e0;border-radius:10px;background:#f6f8f5;color:#627568;cursor:pointer;transition:background-color .16s ease,border-color .16s ease,color .16s ease,transform .16s ease}
.modal-close svg{width:15px;height:15px;stroke:currentColor;stroke-width:1.8;stroke-linecap:round}
.modal-close:hover{transform:rotate(90deg);border-color:#e6c6bd;background:#fff2ee;color:#a24c40}
.modal-close:focus-visible{outline:3px solid #c8dfcc;outline-offset:2px}
</style>

<style scoped>
.drone-review-columns{grid-template-columns:minmax(0,1fr)}
.drone-review-actions{display:flex;align-items:center;justify-content:space-between;gap:16px;padding-top:14px;border-top:1px solid #edf0ec}
.drone-review-actions>div:first-child{display:grid;gap:4px;min-width:0}
.drone-review-actions>div:first-child strong{color:#3f5945;font-size:11px}
.drone-review-actions>div:first-child small{color:#87948a;font-size:9px;line-height:1.6}
.drone-review-actions>div:last-child{display:flex;flex:none;gap:8px}
.drone-review-actions button{min-height:36px;padding:8px 12px;border-radius:8px;font-size:10px;font-weight:650}
.drone-review-actions .approve-button{background:linear-gradient(135deg,#347b50,#236541);box-shadow:0 4px 10px #245e3d1c}
.drone-review-actions .approve-button:hover:not(:disabled){background:linear-gradient(135deg,#3d8a5b,#2b7048)}
.drone-review-actions .return-button:disabled{opacity:.45;cursor:not-allowed}
@media(max-width:640px){.drone-review-actions{align-items:stretch;flex-direction:column}.drone-review-actions>div:last-child{display:grid;grid-template-columns:1fr 1fr}.drone-review-actions button{width:100%}}
</style>
