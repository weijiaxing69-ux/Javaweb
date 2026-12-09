<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { createRecord, listRecords, updateRecord } from '../../api/execution/records.js'
import { listFlightMedia, listObservations } from '../../api/execution/media.js'
import { parseGeometry } from '../../utils/coordinates.js'
import AreaTaskMap from './AreaTaskMap.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const reviewerId = sessionStorage.getItem('senzhi-user-id') || ''
const loading = ref(false)
const saving = ref(false)
const message = ref('')
const error = ref('')
const plan = ref(null)
const sites = ref([])
const execution = ref(null)
const submissions = ref([])
const acceptances = ref([])
const exceptions = ref([])
const checks = ref([])
const positions = ref([])
const flights = ref([])
const observations = ref([])
const flightMedia = ref({})
const selectedSubmissionId = ref('')
const opinion = ref('')

function parseJson(value, fallback = {}) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') { try { return JSON.parse(value) } catch { return fallback } }
  return fallback
}
function bool(value) { return value === true || value === 1 || value === '1' }
function tell(text, isError = false) { message.value = text; error.value = isError ? text : '' }
function dateLabel(value) { return value ? String(value).replace('T', ' ').slice(0, 16) : '—' }
function siteName(id) { return sites.value.find(site => String(site.id) === String(id))?.code || '未关联点位' }

const areaSnapshot = computed(() => parseJson(plan.value?.area_snapshot))
const taskSnapshot = computed(() => parseJson(plan.value?.task_snapshot))
const requirements = computed(() => parseJson(plan.value?.requirements))
const isDrone = computed(() => (taskSnapshot.value.executionMethod || taskSnapshot.value.execution_method) === 'DRONE')
const workBoundary = computed(() => parseGeometry(areaSnapshot.value.workAreaBoundary))
const scopeBoundary = computed(() => parseGeometry(areaSnapshot.value.scopeBoundary || areaSnapshot.value.subareaBoundary || areaSnapshot.value.workAreaBoundary))
const taskBoundary = computed(() => parseGeometry(areaSnapshot.value.taskBoundary || areaSnapshot.value.boundary || scopeBoundary.value))
const mapSites = computed(() => sites.value.map(site => ({ ...site, siteId: site.id, geometry: parseGeometry(site.geometry) })))
const selectedSubmission = computed(() => submissions.value.find(item => String(item.id) === String(selectedSubmissionId.value)) || null)
const selectedAcceptance = computed(() => acceptances.value.find(item => String(item.submission_id) === String(selectedSubmissionId.value)) || null)
const currentExceptions = computed(() => exceptions.value.filter(item => String(item.execution_id) === String(execution.value?.id)))
const pendingExceptions = computed(() => currentExceptions.value.filter(item => item.status === 'PENDING'))
const currentChecks = computed(() => checks.value.filter(item => String(item.execution_id) === String(execution.value?.id)))
const currentPositions = computed(() => positions.value.filter(item => String(item.execution_id) === String(execution.value?.id)))
const currentFlights = computed(() => flights.value.filter(item => String(item.execution_id) === String(execution.value?.id)))
const actualPositions = computed(() => currentPositions.value.map(position => {
  const check = currentChecks.value.find(item => String(item.position_id) === String(position.id))
  const site = sites.value.find(item => String(item.id) === String(check?.site_id))
  return { code: site?.code || '', longitude: position.raw_longitude, latitude: position.raw_latitude, source: position.source, correctedLongitude: position.corrected_longitude, correctedLatitude: position.corrected_latitude }
}))

function acceptedWaiver(site, field) {
  return currentExceptions.value.some(item => item.status === 'APPROVED' && (item.site_id == null || String(item.site_id) === String(site.id)) && bool(item[field]))
}
function latestCheck(site) { return currentChecks.value.filter(item => String(item.site_id) === String(site.id)).sort((a, b) => Number(b.id) - Number(a.id))[0] }
function siteMedia(site) { return observations.value.filter(item => String(item.site_id) === String(site.id)).flatMap(item => item.media || []) }
function reviewProblems() {
  const problems = []
  for (const site of sites.value) {
    if (site.site_type === 'POINT' && bool(site.must_visit) && latestCheck(site)?.result !== 'PASSED' && !acceptedWaiver(site, 'waive_arrival')) problems.push(`${site.code} 必到点没有通过核验或批准例外`)
    const media = siteMedia(site)
    const photoCount = media.filter(item => item.media_type === 'IMAGE').length
    const audioCount = media.filter(item => item.media_type === 'AUDIO').length
    if (site.site_type === 'POINT' && (photoCount < Number(site.min_photos || 0) || audioCount < Number(site.min_audio || 0)) && !acceptedWaiver(site, 'waive_material')) problems.push(`${site.code} 照片/音频不足，且没有已批准的材料例外`)
  }
  if (pendingExceptions.value.length) problems.push(`${pendingExceptions.value.length} 条现场例外仍待处理`)
  if (isDrone.value && !currentFlights.value.some(item => item.ended_at)) problems.push('没有已结束的无人机架次')
  if (isDrone.value && currentFlights.value.filter(item => item.ended_at).some(item => !(flightMedia.value[String(item.id)] || []).some(media => media.media_type === 'IMAGE'))) problems.push('已结束的无人机架次缺少原始影像')
  return problems
}
const approveProblems = computed(reviewProblems)

async function load() {
  if (!taskId.value) return tell('缺少任务 ID。', true)
  loading.value = true; message.value = ''; error.value = ''
  try {
    const [plans, allSites, executions, allSubmissions, allAcceptances, allExceptions, allChecks, allPositions, allFlights] = await Promise.all([
      listRecords('task_plan'), listRecords('plan_site'), listRecords('field_execution'), listRecords('task_submission'),
      listRecords('task_acceptance'), listRecords('field_exception'), listRecords('arrival_check'), listRecords('position_record'), listRecords('flight_record')
    ])
    const taskPlans = plans.filter(row => String(row.task_id) === taskId.value).sort((a, b) => Number(b.version_no) - Number(a.version_no))
    const publishedPlan = taskPlans.find(row => row.status === 'PUBLISHED')
    if (!publishedPlan) throw new Error('没有读取到已发布计划。')
    plan.value = publishedPlan
    sites.value = allSites.filter(row => String(row.plan_id) === String(publishedPlan.id)).sort((a, b) => Number(a.order_no) - Number(b.order_no))
    execution.value = executions.find(row => String(row.task_id) === taskId.value && String(row.plan_id) === String(publishedPlan.id)) || null
    const executionId = String(execution.value?.id || '')
    submissions.value = allSubmissions.filter(row => String(row.execution_id) === executionId).sort((a, b) => Number(b.submission_no) - Number(a.submission_no))
    acceptances.value = allAcceptances
    exceptions.value = allExceptions
    checks.value = allChecks
    positions.value = allPositions
    flights.value = allFlights
    observations.value = execution.value ? await listObservations(taskId.value, execution.value.id) : []
    const mediaRows = await Promise.all(currentFlights.value.map(async flight => [String(flight.id), await listFlightMedia(taskId.value, flight.id)]))
    flightMedia.value = Object.fromEntries(mediaRows)
    const selected = submissions.value.find(row => row.status === 'PENDING') || submissions.value[0]
    selectedSubmissionId.value = selected ? String(selected.id) : ''
  } catch (cause) {
    plan.value = null; sites.value = []; execution.value = null; submissions.value = []; exceptions.value = []; checks.value = []; positions.value = []; flights.value = []; observations.value = []; flightMedia.value = {}
    tell(cause.message || '读取验收数据失败。', true)
  } finally { loading.value = false }
}

async function decide(decision) {
  if (!selectedSubmission.value) return tell('请先选择一份提交成果。', true)
  if (selectedAcceptance.value) return tell('这份提交已有验收记录。补正后应新建一次成果提交。', true)
  if (!reviewerId) return tell('当前会话缺少验收人 ID，请重新选择管理员身份。', true)
  if (!opinion.value.trim()) return tell('请填写具体验收意见。', true)
  if (decision === 'APPROVE' && approveProblems.value.length) return tell('当前材料不满足通过条件：' + approveProblems.value.join('；'), true)
  saving.value = true
  try {
    const checkSnapshot = {
      planId: Number(plan.value.id), planVersion: Number(plan.value.version_no),
      requiredSites: sites.value.filter(site => site.site_type === 'POINT' && bool(site.must_visit)).map(site => ({ siteId: site.id, code: site.code, latestCheck: latestCheck(site) || null, arrivalWaived: acceptedWaiver(site, 'waive_arrival'), materialWaived: acceptedWaiver(site, 'waive_material'), media: siteMedia(site) })),
      pendingExceptionIds: pendingExceptions.value.map(item => item.id), flightIds: currentFlights.value.map(item => item.id), observations: observations.value, flightMedia: flightMedia.value, problems: approveProblems.value
    }
    await createRecord('task_acceptance', {
      submission_id: Number(selectedSubmission.value.id), reviewer_id: Number(reviewerId), decision,
      opinion: opinion.value.trim(), check_snapshot: checkSnapshot
    })
    await updateRecord('task_submission', selectedSubmission.value.id, { status: decision === 'APPROVE' ? 'APPROVED' : 'RETURNED' })
    opinion.value = ''
    tell(decision === 'APPROVE' ? '验收通过，task_acceptance 和 task_submission 已更新。' : '已退回补正，原提交和验收意见均已保留。')
    await load()
  } catch (cause) { tell(cause.message || '保存验收决定失败。若验收记录已写入，请刷新确认后再操作。', true) }
  finally { saving.value = false }
}

async function reviewException(item, status) {
  if (!reviewerId) return tell('当前会话缺少验收人 ID。', true)
  if (!opinion.value.trim()) return tell('处理例外前，请在验收意见框中填写理由。', true)
  saving.value = true
  try {
    await updateRecord('field_exception', item.id, {
      status, reviewer_id: Number(reviewerId), review_note: opinion.value.trim(), reviewed_at: new Date().toISOString().slice(0, 19).replace('T', ' ')
    })
    opinion.value = ''
    tell(`例外 ${item.id} 已${status === 'APPROVED' ? '批准' : '驳回'}。`)
    await load()
  } catch (cause) { tell(cause.message || '处理现场例外失败。', true) }
  finally { saving.value = false }
}

onMounted(load)
watch(taskId, load)
</script>

<template>
  <div class="page-stack acceptance-page">
    <header class="page-heading"><div><span class="eyebrow">成果核验 · 任务 {{ taskId }}</span><h1>计划执行对照与成果验收</h1><p>验收记录写入 task_acceptance；退回状态同步到 task_submission。</p></div><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '读取中…' : '刷新验收数据' }}</button></header>
    <p v-if="message" class="feedback" :class="error ? 'is-error' : 'is-success'" role="status">{{ message }}</p>
    <section v-if="plan" class="summary-card surface-card"><div><span class="eyebrow">计划 V{{ plan.version_no }} · {{ isDrone ? '无人机巡查' : '地面走查' }}</span><h2>{{ taskSnapshot.taskNo || taskSnapshot.task_no || `任务 ${taskId}` }}</h2><p>{{ areaSnapshot.workAreaName || '作业区未记录' }} · 执行批次 {{ execution ? `#${execution.id}` : '尚未开始' }}</p></div><strong>{{ submissions.filter(item => item.status === 'PENDING').length }} 份待验收</strong></section>
    <section v-if="plan" class="review-map surface-card"><AreaTaskMap :work-area-boundary="workBoundary" :scope-boundary="scopeBoundary" :task-boundary="taskBoundary" :survey-area="parseGeometry(requirements.drone?.surveyArea)" :takeoff-point="parseGeometry(requirements.drone?.takeoffPoint)" :landing-point="parseGeometry(requirements.drone?.landingPoint)" :sites="mapSites" :actual-positions="actualPositions" :task-label="`任务 ${taskId} · 计划与实测对照`" /></section>
    <div v-if="plan" class="review-layout">
      <section class="surface-card submissions-card"><div class="section-heading"><div><span class="eyebrow">提交历史</span><h2>成果列表</h2></div><span class="step-number">{{ submissions.length }}</span></div>
        <button v-for="submission in submissions" :key="submission.id" class="submission-row" :class="{ selected: selectedSubmissionId === String(submission.id) }" @click="selectedSubmissionId = String(submission.id)"><span><strong>第 {{ submission.submission_no }} 次提交</strong><small>{{ dateLabel(submission.created_at) }} · {{ submission.summary }}</small></span><b>{{ submission.status === 'PENDING' ? '待验收' : submission.status === 'RETURNED' ? '需补正' : '已通过' }}</b></button>
        <p v-if="!submissions.length" class="empty-text">当前执行批次还没有提交成果。</p>
        <div v-if="selectedSubmission" class="submission-snapshot"><strong>本次提交快照</strong><p>{{ selectedSubmission.summary }}</p><small>提交人 ID {{ selectedSubmission.submitted_by }} · {{ dateLabel(selectedSubmission.created_at) }}</small><article v-if="selectedAcceptance"><b>{{ selectedAcceptance.decision === 'APPROVE' ? '验收通过' : '退回补正' }}</b><span>{{ selectedAcceptance.opinion }}</span></article></div>
      </section>
      <section class="surface-card review-card"><div class="section-heading"><div><span class="eyebrow">验收意见</span><h2>{{ selectedAcceptance ? '已完成验收' : '处理成果' }}</h2></div></div>
        <div class="counts"><span>计划点 {{ sites.length }}</span><span>定位 {{ currentPositions.length }}</span><span>核验 {{ currentChecks.length }}</span><span>例外 {{ currentExceptions.length }}</span><span>架次 {{ currentFlights.length }}</span><span>观察 {{ observations.length }}</span></div>
        <div class="review-media-evidence"><strong>媒体样本</strong><template v-if="!isDrone"><article v-for="site in sites.filter(item=>item.site_type==='POINT')" :key="site.id"><b>{{ site.code }} · 照片 {{ siteMedia(site).filter(item=>item.media_type==='IMAGE').length }}/{{ site.min_photos }}，音频 {{ siteMedia(site).filter(item=>item.media_type==='AUDIO').length }}/{{ site.min_audio }}</b><a v-for="media in siteMedia(site)" :key="media.file_id" :href="media.content_url" target="_blank" rel="noopener">{{ media.original_name }} · {{ media.media_type==='IMAGE'?'照片':'音频' }}</a></article></template><template v-else><article v-for="flight in currentFlights" :key="flight.id"><b>{{ flight.flight_no }} · {{ flightMedia[String(flight.id)]?.length || 0 }} 个文件</b><a v-for="media in flightMedia[String(flight.id)] || []" :key="media.file_id" :href="media.content_url" target="_blank" rel="noopener">{{ media.original_name }} · {{ media.media_type==='IMAGE'?'原始影像':'音频' }}</a></article></template><p v-if="!isDrone && !observations.length">暂无观察附件。</p><p v-if="isDrone && !currentFlights.length">暂无架次附件。</p></div>
        <ul v-if="approveProblems.length" class="problem-list"><li v-for="problem in approveProblems" :key="problem">{{ problem }}</li></ul><p v-else class="ready-note">点位核验、例外及架次检查已满足当前页面规则。</p>
        <p class="media-note">文件以原始上传件保存并关联观察样本或架次；演示定位记录会显示 TEST 来源，不会伪装成 GPS。</p>
        <label>验收意见<textarea v-model.trim="opinion" rows="5" placeholder="退回时写明具体补正内容；通过时记录核验结论" :disabled="Boolean(selectedAcceptance)" /></label>
        <div class="decision-actions"><button class="secondary-button" :disabled="saving || !selectedSubmission || Boolean(selectedAcceptance)" @click="decide('RETURN')">{{ saving ? '保存中…' : '退回补正' }}</button><button class="primary-button" :disabled="saving || !selectedSubmission || Boolean(selectedAcceptance) || approveProblems.length > 0" @click="decide('APPROVE')">{{ saving ? '保存中…' : '通过并归档' }}</button></div>
      </section>
    </div>
    <section v-if="plan" class="surface-card exception-card"><div class="section-heading"><div><span class="eyebrow">现场例外</span><h2>例外审核</h2></div><span class="step-number">{{ currentExceptions.length }}</span></div><article v-for="item in currentExceptions" :key="item.id" class="exception-row"><div><strong>{{ siteName(item.site_id) }} · {{ item.exception_type }}</strong><p>{{ item.reason }}</p><small>{{ item.status === 'PENDING' ? '待处理' : item.status === 'APPROVED' ? '已批准' : '已驳回' }} · {{ item.review_note || '暂无处理意见' }}</small></div><div v-if="item.status === 'PENDING'" class="exception-actions"><button :disabled="saving" @click="reviewException(item, 'REJECTED')">驳回</button><button :disabled="saving" @click="reviewException(item, 'APPROVED')">批准</button></div></article><p v-if="!currentExceptions.length" class="empty-text">没有现场例外记录。</p></section>
    <section v-if="!plan && !loading" class="surface-card empty-text">未找到已发布的计划。</section>
  </div>
</template>

<style scoped>
.page-heading,.summary-card,.section-heading{display:flex;justify-content:space-between;align-items:center;gap:14px}.page-heading{align-items:flex-end}.page-heading h1{margin:4px 0}.page-heading p,.summary-card p{margin:5px 0 0;color:#819087;font-size:11px}.summary-card,.submissions-card,.review-card,.exception-card,.review-map{padding:17px;border:1px solid #e4eae4;border-radius:13px;background:#fff}.summary-card h2,.section-heading h2{margin:4px 0;color:#344b3a;font-size:16px}.summary-card>strong{color:#477650;font-size:11px}.review-map :deep(.area-task-map-host){height:370px}.section-heading{margin-bottom:13px}.step-number{padding:7px 10px;border-radius:8px;background:#edf4ef;color:#39734b;font-size:10px}.review-layout{display:grid;grid-template-columns:1fr 1fr;gap:14px}.submission-row{display:flex;width:100%;justify-content:space-between;gap:12px;margin-bottom:7px;padding:10px;border:1px solid #e6ece5;border-radius:9px;background:#fff;color:#43584a;text-align:left;cursor:pointer}.submission-row.selected{border-color:#8ab391;background:#f5faf4}.submission-row span{display:grid;gap:4px;min-width:0}.submission-row strong{font-size:10px}.submission-row small{overflow:hidden;color:#849087;font-size:9px;text-overflow:ellipsis;white-space:nowrap}.submission-row b{flex:none;color:#477650;font-size:9px}.submission-snapshot{margin-top:14px;padding:11px;border-radius:9px;background:#f5f8f4;color:#4e6254;font-size:10px}.submission-snapshot>strong{font-size:11px}.submission-snapshot p{line-height:1.6}.submission-snapshot small{color:#87938a}.submission-snapshot article{display:grid;gap:5px;margin-top:10px;padding-top:9px;border-top:1px solid #e4eae3}.counts{display:flex;flex-wrap:wrap;gap:6px}.counts span{padding:6px 8px;border-radius:7px;background:#f0f4ef;color:#59715e;font-size:9px}.problem-list{display:grid;gap:6px;padding-left:18px;color:#a25343;font-size:10px;line-height:1.6}.ready-note,.media-note{padding:9px;border-radius:7px;background:#eaf4eb;color:#40744b;font-size:10px;line-height:1.6}.media-note{background:#fff4e6;color:#8a6739}.review-card label{display:grid;gap:6px;color:#637268;font-size:10px}.review-card textarea{width:100%;padding:9px;border:1px solid #dce4dc;border-radius:8px;color:#354b3b;font:inherit;resize:vertical}.decision-actions{display:flex;justify-content:flex-end;gap:8px;margin-top:11px}.decision-actions button,.exception-actions button{padding:8px 11px;border:1px solid #dce4dc;border-radius:7px;background:#fff;color:#477353;font-size:10px}.decision-actions .primary-button{border:0;background:#286345;color:#fff}.exception-row{display:flex;justify-content:space-between;gap:12px;padding:12px 0;border-top:1px solid #edf0ec}.exception-row strong{font-size:11px;color:#405747}.exception-row p{margin:5px 0;color:#66756a;font-size:10px}.exception-row small{color:#8b968e;font-size:9px}.exception-actions{display:flex;gap:6px;align-items:flex-start}.exception-actions button:last-child{background:#286345;color:#fff}.empty-text{color:#7d8a80;font-size:10px;line-height:1.6}.feedback{padding:10px;border-radius:8px;font-size:11px}.is-error{background:#fff0ec;color:#a1473c}.is-success{background:#eaf5ec;color:#2f7549}@media(max-width:850px){.review-layout{grid-template-columns:1fr}}@media(max-width:600px){.page-heading,.summary-card{align-items:flex-start;flex-direction:column}.review-map :deep(.area-task-map-host){height:300px}.exception-row{align-items:flex-start;flex-direction:column}}
.review-media-evidence{display:grid;gap:7px;margin:12px 0;padding:10px;border:1px solid #e8eee7;border-radius:8px;background:#fafcf9}.review-media-evidence>strong{color:#536b58;font-size:10px}.review-media-evidence article{display:grid;gap:4px;padding-top:6px;border-top:1px solid #edf0ec}.review-media-evidence b{color:#5b6c60;font-size:9px}.review-media-evidence a{color:#34754a;font-size:9px}.review-media-evidence p{margin:0;color:#859188;font-size:9px}
</style>
