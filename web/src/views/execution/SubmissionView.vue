<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { createRecord, listRecords } from '../../api/execution/records.js'
import { listFlightMedia, listObservations } from '../../api/execution/media.js'
import { parseGeometry } from '../../utils/coordinates.js'
import AreaTaskMap from './AreaTaskMap.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const userId = sessionStorage.getItem('senzhi-user-id') || ''
const loading = ref(false)
const saving = ref(false)
const error = ref('')
const message = ref('')
const execution = ref(null)
const plan = ref(null)
const sites = ref([])
const positions = ref([])
const checks = ref([])
const exceptions = ref([])
const flights = ref([])
const submissions = ref([])
const summary = ref('')
const observations = ref([])
const flightMedia = ref({})

function parseJson(value, fallback = {}) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') { try { return JSON.parse(value) } catch { return fallback } }
  return fallback
}
function bool(value) { return value === true || value === 1 || value === '1' }
function tell(text, kind = 'info') { message.value = text; error.value = kind === 'error' ? text : '' }
function timeLabel(value) { return value ? String(value).replace('T', ' ').slice(0, 16) : '—' }
function pointLabel(geometry) {
  const value = parseGeometry(geometry)
  if (value?.type === 'Point') return value.coordinates.map(number => Number(number).toFixed(6)).join(', ')
  if (value?.type === 'LineString') return `样线 · ${value.coordinates?.length || 0} 个节点`
  return '—'
}

const areaSnapshot = computed(() => parseJson(plan.value?.area_snapshot))
const requirements = computed(() => parseJson(plan.value?.requirements))
const taskSnapshot = computed(() => parseJson(plan.value?.task_snapshot))
const isDrone = computed(() => (taskSnapshot.value.executionMethod || taskSnapshot.value.execution_method || route.query.method) === 'DRONE')
const workBoundary = computed(() => parseGeometry(areaSnapshot.value.workAreaBoundary))
const scopeBoundary = computed(() => parseGeometry(areaSnapshot.value.scopeBoundary || areaSnapshot.value.subareaBoundary || areaSnapshot.value.workAreaBoundary))
const taskBoundary = computed(() => parseGeometry(areaSnapshot.value.taskBoundary || areaSnapshot.value.boundary || scopeBoundary.value))
const mapSites = computed(() => sites.value.map(site => ({ ...site, siteId: site.id, geometry: parseGeometry(site.geometry) })))
const pendingExceptions = computed(() => exceptions.value.filter(item => item.status === 'PENDING'))
const droneFlights = computed(() => flights.value.filter(item => String(item.execution_id) === String(execution.value?.id)))
const approvedExceptions = computed(() => exceptions.value.filter(item => item.status === 'APPROVED'))

function siteException(site, field) {
  return approvedExceptions.value.some(item => (item.site_id == null || String(item.site_id) === String(site.id)) && bool(item[field]))
}
function latestCheck(site) { return checks.value.find(item => String(item.site_id) === String(site.id)) }
function arrivalSatisfied(site) { return latestCheck(site)?.result === 'PASSED' || siteException(site, 'waive_arrival') }
function materialSatisfied(site) {
  const media = observations.value.filter(item => String(item.site_id) === String(site.id)).flatMap(item => item.media || [])
  const photos = media.filter(item => item.media_type === 'IMAGE').length
  const audio = media.filter(item => item.media_type === 'AUDIO').length
  return (photos >= Number(site.min_photos || 0) && audio >= Number(site.min_audio || 0)) || siteException(site, 'waive_material')
}
function siteMedia(site) { return observations.value.filter(item => String(item.site_id) === String(site.id)).flatMap(item => item.media || []) }

const readiness = computed(() => {
  const issues = []
  if (!execution.value) issues.push('还没有执行批次，请先从现场执行页开始任务。')
  if (!sites.value.length) issues.push('计划里没有可核对的点位或样线。')
  for (const site of sites.value) {
    if (site.site_type === 'POINT' && bool(site.must_visit) && !arrivalSatisfied(site)) issues.push(`${site.code} 尚未通过到达核验或获批例外`)
    if (site.site_type === 'POINT' && !materialSatisfied(site)) issues.push(`${site.code} 的照片/音频数量不足，或尚未获批材料例外`)
  }
  if (pendingExceptions.value.length) issues.push(`${pendingExceptions.value.length} 条现场例外还在等待负责人处理`)
  if (isDrone.value && !droneFlights.value.some(item => item.ended_at)) issues.push('无人机任务至少需要一条已填写结束时间的架次记录')
  if (isDrone.value && droneFlights.value.filter(item => item.ended_at).some(item => !(flightMedia.value[String(item.id)] || []).some(media => media.media_type === 'IMAGE'))) issues.push('已结束的无人机架次还没有上传原始影像')
  if (!userId) issues.push('会话没有用户 ID，请重新选择工作身份')
  return { ready: issues.length === 0, issues }
})

async function load() {
  if (!taskId.value) return tell('缺少任务 ID。', 'error')
  loading.value = true
  error.value = ''; message.value = ''
  try {
    const [plans, allSites, executions, allPositions, allChecks, allExceptions, allFlights, allSubmissions] = await Promise.all([
      listRecords('task_plan'), listRecords('plan_site'), listRecords('field_execution'), listRecords('position_record'),
      listRecords('arrival_check'), listRecords('field_exception'), listRecords('flight_record'), listRecords('task_submission')
    ])
    const taskPlans = plans.filter(row => String(row.task_id) === taskId.value).sort((a, b) => Number(b.version_no) - Number(a.version_no))
    const publishedPlan = taskPlans.find(row => row.status === 'PUBLISHED')
    if (!publishedPlan) throw new Error('没有读取到已发布的任务计划。')
    plan.value = publishedPlan
    sites.value = allSites.filter(row => String(row.plan_id) === String(publishedPlan.id)).sort((a, b) => Number(a.order_no) - Number(b.order_no))
    execution.value = executions.find(row => String(row.task_id) === taskId.value && String(row.plan_id) === String(publishedPlan.id)) || null
    const executionId = String(execution.value?.id || '')
    positions.value = allPositions.filter(row => String(row.execution_id) === executionId)
    checks.value = allChecks.filter(row => String(row.execution_id) === executionId).sort((a, b) => Number(b.id) - Number(a.id))
    exceptions.value = allExceptions.filter(row => String(row.execution_id) === executionId).sort((a, b) => Number(b.id) - Number(a.id))
    flights.value = allFlights.filter(row => String(row.execution_id) === executionId).sort((a, b) => Number(b.id) - Number(a.id))
    submissions.value = allSubmissions.filter(row => String(row.execution_id) === executionId).sort((a, b) => Number(b.submission_no) - Number(a.submission_no))
    observations.value = execution.value ? await listObservations(taskId.value, execution.value.id) : []
    const mediaRows = await Promise.all(droneFlights.value.map(async flight => [String(flight.id), await listFlightMedia(taskId.value, flight.id)]))
    flightMedia.value = Object.fromEntries(mediaRows)
  } catch (cause) {
    plan.value = null; execution.value = null; sites.value = []; positions.value = []; checks.value = []; exceptions.value = []; flights.value = []; submissions.value = []; observations.value = []; flightMedia.value = {}
    tell(cause.message || '读取提交材料失败。', 'error')
  } finally { loading.value = false }
}

async function submit() {
  if (!readiness.value.ready) return tell('提交条件还未满足，请先处理下方列出的项目。', 'error')
  if (!summary.value.trim()) return tell('请填写现场总结。', 'error')
  saving.value = true
  try {
    const submissionNo = Math.max(0, ...submissions.value.map(item => Number(item.submission_no) || 0)) + 1
    const resultSnapshot = {
      taskId: Number(taskId.value), planId: Number(plan.value.id), planVersion: Number(plan.value.version_no),
      areaSnapshot: parseJson(plan.value.area_snapshot), requirements: requirements.value,
      sites: sites.value, positions: positions.value, arrivalChecks: checks.value,
      exceptions: exceptions.value, flights: flights.value, observations: observations.value, flightMedia: flightMedia.value
    }
    await createRecord('task_submission', {
      execution_id: Number(execution.value.id), submitted_by: Number(userId), submission_no: submissionNo,
      summary: summary.value.trim(), result_snapshot: resultSnapshot, status: 'PENDING'
    })
    summary.value = ''
    tell(`第 ${submissionNo} 次成果已写入 task_submission，等待验收。`, 'success')
    await load()
  } catch (cause) { tell(cause.message || '提交成果失败。', 'error') }
  finally { saving.value = false }
}

onMounted(load)
watch(taskId, load)
</script>

<template>
  <div class="page-stack submission-page">
    <header class="page-heading"><div><span class="eyebrow">外业执行 · 任务 {{ taskId }}</span><h1>成果提交</h1><p>从执行表读取核验证据，将计划版本、位置、例外、观察和架次快照写入 task_submission。</p></div><button class="secondary-button" :disabled="loading" @click="load">{{ loading ? '读取中…' : '刷新' }}</button></header>
    <p v-if="message" class="feedback" :class="error ? 'is-error' : 'is-success'" role="status">{{ message }}</p>
    <section v-if="plan" class="submission-context surface-card"><div><span class="eyebrow">计划 V{{ plan.version_no }} · {{ isDrone ? '无人机巡查' : '地面走查' }}</span><h2>{{ taskSnapshot.taskNo || taskSnapshot.task_no || `任务 ${taskId}` }}</h2><p>{{ areaSnapshot.workAreaName || '作业区未记录' }} · 执行批次 {{ execution ? `#${execution.id}` : '尚未开始' }}</p></div><span class="step-number">{{ submissions.length }} 次提交</span></section>
    <section v-if="plan" class="submission-map surface-card"><AreaTaskMap :work-area-boundary="workBoundary" :scope-boundary="scopeBoundary" :task-boundary="taskBoundary" :survey-area="parseGeometry(requirements.drone?.surveyArea)" :takeoff-point="parseGeometry(requirements.drone?.takeoffPoint)" :landing-point="parseGeometry(requirements.drone?.landingPoint)" :sites="mapSites" :task-label="`任务 ${taskId} · 发布计划与现场证据`" /></section>
    <section v-if="plan" class="surface-card evidence-card"><div class="section-heading"><div><span class="eyebrow">计划与执行对照</span><h2>点位、定位与材料要求</h2></div><span class="step-number">{{ sites.length }}</span></div>
      <div class="table-scroll"><table><thead><tr><th>点位/样线</th><th>计划坐标 WGS84</th><th>材料要求 / 已上传</th><th>最近核验</th></tr></thead><tbody><tr v-for="site in sites" :key="site.id"><td><strong>{{ site.code }} · {{ site.name }}</strong><small>{{ site.site_type === 'LINE' ? '计划样线' : bool(site.must_visit) ? '必到点' : '非必到点' }}</small></td><td>{{ pointLabel(site.geometry) }}</td><td>照片 {{ site.min_photos }} · 音频 {{ site.min_audio }}<small>已上传照片 {{ siteMedia(site).filter(item=>item.media_type==='IMAGE').length }} · 音频 {{ siteMedia(site).filter(item=>item.media_type==='AUDIO').length }}</small><div class="media-links"><a v-for="media in siteMedia(site)" :key="media.file_id" :href="media.content_url" target="_blank" rel="noopener">{{ media.original_name }}</a></div></td><td>{{ site.site_type === 'LINE' ? '不适用' : latestCheck(site)?.result === 'PASSED' ? `通过 · ${latestCheck(site).distance_m} 米` : latestCheck(site)?.result === 'FAILED' ? `未通过 · ${latestCheck(site).reason}` : '未核验' }}</td></tr><tr v-if="!sites.length"><td colspan="4">暂无计划项。</td></tr></tbody></table></div>
      <div class="evidence-counts"><span>定位记录 {{ positions.length }}</span><span>到达核验 {{ checks.length }}</span><span>现场例外 {{ exceptions.length }}</span><span>架次 {{ flights.length }}</span><span>观察草稿 {{ observations.length }}</span></div>
      <p class="media-warning">材料统计来自已关联到观察记录或无人机架次的文件样本；演示模拟定位会保留 TEST 来源标记，不作为 GPS 实测。</p>
    </section>
    <section v-if="plan" class="submission-layout">
      <section class="surface-card readiness-card"><div class="section-heading"><div><span class="eyebrow">提交前检查</span><h2>{{ readiness.ready ? '可以提交' : '还不能提交' }}</h2></div><span class="step-number">{{ readiness.issues.length ? '!' : '✓' }}</span></div><ul v-if="readiness.issues.length"><li v-for="issue in readiness.issues" :key="issue">{{ issue }}</li></ul><p v-else>必到点、现场例外和架次要求均已满足。</p><div v-if="submissions.length" class="submission-history"><strong>提交历史</strong><article v-for="item in submissions" :key="item.id"><span>第 {{ item.submission_no }} 次 · {{ timeLabel(item.created_at) }}</span><b>{{ item.status === 'PENDING' ? '待验收' : item.status === 'RETURNED' ? '需补正' : '已通过' }}</b><small>{{ item.summary }}</small></article></div></section>
      <section class="surface-card submit-card"><div class="section-heading"><div><span class="eyebrow">成果总结</span><h2>提交本次任务</h2></div></div><label>现场总结<textarea v-model.trim="summary" rows="7" placeholder="说明调查过程、主要观察和需要负责人关注的情况" /></label><button class="primary-button" :disabled="saving || !readiness.ready" @click="submit">{{ saving ? '提交中…' : '提交验收' }}</button></section>
    </section>
    <section v-if="!plan && !loading" class="surface-card empty-state">没有找到该任务的已发布计划。</section>
  </div>
</template>

<style scoped>
.page-heading,.submission-context,.section-heading{display:flex;align-items:center;justify-content:space-between;gap:14px}.page-heading{align-items:flex-end}.page-heading h1{margin:4px 0}.page-heading p,.submission-context p{margin:5px 0 0;color:#819087;font-size:11px}.submission-context,.evidence-card,.readiness-card,.submit-card{padding:18px;border:1px solid #e4eae4;border-radius:13px;background:#fff}.submission-context h2,.section-heading h2{margin:4px 0;color:#344b3a;font-size:16px}.step-number{padding:8px 10px;border-radius:8px;background:#edf4ef;color:#39734b;font-size:10px}.submission-map{padding:14px;border:1px solid #e4eae4;border-radius:13px;background:#fff}.submission-map :deep(.area-task-map-host){height:360px}.section-heading{margin-bottom:13px}.table-scroll{overflow:auto}table{width:100%;border-collapse:collapse;text-align:left}th{padding:9px;background:#edf3e9;color:#516a57;font-size:10px}td{padding:10px;border-bottom:1px solid #edf0ec;color:#526257;font-size:10px}td strong,td small{display:block}td small{margin-top:4px;color:#87938a;font-size:9px}.evidence-counts{display:flex;flex-wrap:wrap;gap:8px;margin-top:13px}.evidence-counts span{padding:6px 8px;border-radius:7px;background:#f1f5f0;color:#55705b;font-size:9px}.media-warning{margin:12px 0 0;padding:10px;border-radius:8px;background:#fff4e6;color:#8a6739;font-size:10px;line-height:1.6}.submission-layout{display:grid;grid-template-columns:1fr 1fr;gap:14px}.readiness-card ul{display:grid;gap:8px;padding-left:18px;color:#a25242;font-size:10px;line-height:1.6}.readiness-card>p{color:#4e7656;font-size:11px}.submit-card label{display:grid;gap:6px;color:#65756a;font-size:10px}.submit-card textarea{width:100%;padding:10px;border:1px solid #dce4dc;border-radius:8px;color:#354b3b;font:inherit;resize:vertical}.submit-card button{margin-top:12px}.submission-history{display:grid;gap:8px;margin-top:14px}.submission-history>strong{font-size:11px}.submission-history article{display:grid;grid-template-columns:1fr auto;gap:5px;padding:9px;border-top:1px solid #edf0ec;color:#596c5e;font-size:10px}.submission-history small{grid-column:1/-1;color:#829087}.feedback{padding:10px;border-radius:8px;font-size:11px}.is-error{background:#fff0ec;color:#a1473c}.is-success{background:#eaf5ec;color:#2f7549}.empty-state{padding:20px;color:#7d8a80;font-size:11px}@media(max-width:820px){.submission-layout{grid-template-columns:1fr}}@media(max-width:600px){.page-heading,.submission-context{align-items:flex-start;flex-direction:column}.submission-map :deep(.area-task-map-host){height:300px}}
.media-links{display:grid;gap:3px;margin-top:4px}.media-links a{color:#34754a;font-size:9px}
</style>
