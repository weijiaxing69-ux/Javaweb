<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getPlanDraft, savePlanDraft, publishPlan, getPlanVersions, getPlanVersion } from '../../api/execution/plan.js'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const loading = ref(false)
const saving = ref(false)
const publishing = ref(false)
const dirty = ref(false)
const publishedPlanId = ref(null)
const message = ref('')
const messageKind = ref('info')
const historyLoading = ref(false)
const historyMessage = ref('')
const publishedVersions = ref([])
const selectedVersion = ref(null)
const updatedAt = ref(null)
const planId = ref(null)
const versionNo = ref(null)
const lockVersion = ref(0)
const sites = ref([])
const snapshots = reactive({ area: '{}', requirements: '{}', task: '{}' })
const dronePlan = reactive({
  enabled: false,
  surveyAreaText: '',
  takeoffPointText: '',
  landingPointText: '',
  imageRequirementsText: '{}'
})

function blankSite() {
  return {
    code: '', name: '', siteType: 'POINT', orderNo: sites.value.length,
    geometryText: '{\n  "type": "Point",\n  "coordinates": [116.3, 40.0]\n}',
    mustVisit: true, arrivalRadiusM: 50, maxAccuracyM: 30,
    minPhotos: 1, minAudio: 0, instructions: ''
  }
}

function tell(text, kind = 'info') {
  message.value = text
  messageKind.value = kind
}

function applyRequirements(value) {
  const requirements = value && typeof value === 'object' && !Array.isArray(value) ? { ...value } : {}
  const drone = requirements.drone && typeof requirements.drone === 'object' && !Array.isArray(requirements.drone)
    ? requirements.drone : {}
  delete requirements.drone
  snapshots.requirements = JSON.stringify(requirements, null, 2)
  dronePlan.enabled = Boolean(drone.enabled)
  dronePlan.surveyAreaText = drone.surveyArea ? JSON.stringify(drone.surveyArea, null, 2) : ''
  dronePlan.takeoffPointText = drone.takeoffPoint ? JSON.stringify(drone.takeoffPoint, null, 2) : ''
  dronePlan.landingPointText = drone.landingPoint ? JSON.stringify(drone.landingPoint, null, 2) : ''
  dronePlan.imageRequirementsText = JSON.stringify(drone.imageRequirements ?? {}, null, 2)
}

function buildRequirements() {
  const requirements = parseObject(snapshots.requirements, '采集要求')
  const drone = {
    enabled: Boolean(dronePlan.enabled),
    imageRequirements: parseObject(dronePlan.imageRequirementsText, '无人机影像要求')
  }
  for (const [key, text] of [
    ['surveyArea', dronePlan.surveyAreaText],
    ['takeoffPoint', dronePlan.takeoffPointText],
    ['landingPoint', dronePlan.landingPointText]
  ]) {
    if (!text.trim()) continue
    let geometry
    try { geometry = JSON.parse(text) } catch { throw new Error(`${key}几何 JSON 无效。`) }
    if (!geometry || Array.isArray(geometry) || typeof geometry !== 'object') throw new Error(`${key}必须是 GeoJSON 对象。`)
    const expectedType = key === 'surveyArea' ? 'Polygon' : 'Point'
    if (geometry.type !== expectedType) throw new Error(`${key}必须使用 GeoJSON ${expectedType}。`)
    drone[key] = geometry
  }
  return { ...requirements, drone }
}

async function loadDraft() {
  if (!taskId.value) return tell('缺少任务编号，请从任务详情进入计划页。', 'error')
  loading.value = true
  tell('正在读取草稿…')
  try {
    const data = await getPlanDraft(taskId.value)
    planId.value = data.planId
    versionNo.value = data.versionNo
    lockVersion.value = data.lockVersion ?? 0
    updatedAt.value = data.updatedAt
    snapshots.area = JSON.stringify(data.areaSnapshot ?? {}, null, 2)
    applyRequirements(data.requirements ?? {})
    snapshots.task = JSON.stringify(data.taskSnapshot ?? {}, null, 2)
    sites.value = (data.sites ?? []).map(site => ({
      ...site,
      geometryText: JSON.stringify(site.geometry, null, 2)
    }))
    dirty.value = false
    publishedPlanId.value = null
    selectedVersion.value = null
    await loadVersions()
    tell(data.planId ? '草稿已载入。' : '尚无草稿，填写后首次保存会建立版本。')
  } catch (error) {
    tell(error.message || '读取计划失败。', 'error')
  } finally {
    loading.value = false
  }
}

async function loadVersions() {
  historyLoading.value = true
  historyMessage.value = ''
  try {
    publishedVersions.value = await getPlanVersions(taskId.value)
  } catch (error) {
    publishedVersions.value = []
    historyMessage.value = error.message || '发布历史暂不可用。'
  } finally {
    historyLoading.value = false
  }
}

async function openVersion(id) {
  try {
    selectedVersion.value = await getPlanVersion(taskId.value, id)
  } catch (error) {
    tell(error.message || '读取计划版本失败。', 'error')
  }
}

function addSite() {
  sites.value.push(blankSite())
  dirty.value = true
}

function removeSite(index) {
  sites.value.splice(index, 1)
  sites.value.forEach((site, orderNo) => { site.orderNo = orderNo })
  dirty.value = true
}

function parseObject(text, label) {
  let value
  try { value = JSON.parse(text) } catch { throw new Error(`${label}不是有效 JSON。`) }
  if (!value || Array.isArray(value) || typeof value !== 'object') {
    throw new Error(`${label}必须是 JSON 对象。`)
  }
  return value
}

async function save() {
  if (saving.value || loading.value || !taskId.value) return
  saving.value = true
  tell('正在保存草稿…')
  try {
    const payload = {
      lockVersion: lockVersion.value,
      areaSnapshot: parseObject(snapshots.area, '区域快照'),
      requirements: buildRequirements(),
      taskSnapshot: parseObject(snapshots.task, '任务快照'),
      sites: sites.value.map((site, index) => {
        let geometry
        try { geometry = JSON.parse(site.geometryText) } catch { throw new Error(`第 ${index + 1} 个计划点的几何 JSON 无效。`) }
        return {
          code: site.code,
          name: site.name,
          siteType: site.siteType,
          orderNo: index,
          geometry,
          mustVisit: site.siteType === 'LINE' ? false : Boolean(site.mustVisit),
          arrivalRadiusM: site.siteType === 'POINT' ? Number(site.arrivalRadiusM) : null,
          maxAccuracyM: site.siteType === 'POINT' ? Number(site.maxAccuracyM) : null,
          minPhotos: Number(site.minPhotos),
          minAudio: Number(site.minAudio),
          instructions: site.instructions || null
        }
      })
    }
    const data = await savePlanDraft(taskId.value, payload)
    planId.value = data.planId
    versionNo.value = data.versionNo
    lockVersion.value = data.lockVersion
    updatedAt.value = data.updatedAt
    sites.value = (data.sites ?? []).map(site => ({ ...site, geometryText: JSON.stringify(site.geometry, null, 2) }))
    dirty.value = false
    tell(`已保存第 ${versionNo.value} 版草稿，版本锁为 ${lockVersion.value}。`, 'success')
  } catch (error) {
    tell(error.message || '保存计划失败。', 'error')
  } finally {
    saving.value = false
  }
}

async function publish() {
  if (publishing.value || saving.value || loading.value || !taskId.value) return
  if (!planId.value) return tell('请先保存草稿，再发布计划。', 'error')
  if (dirty.value) return tell('计划有未保存的修改，请先保存再发布。', 'error')
  if (!window.confirm('发布后本版本将只读，并绑定到任务。确认发布当前草稿吗？')) return
  publishing.value = true
  tell('正在校验并发布计划…')
  try {
    const version = await publishPlan(taskId.value, lockVersion.value)
    publishedPlanId.value = version.planId
    selectedVersion.value = version
    await loadVersions()
    tell(`第 ${version.versionNo} 版计划已发布。`, 'success')
  } catch (error) {
    tell(error.message || '发布计划失败。', 'error')
  } finally {
    publishing.value = false
  }
}

onMounted(loadDraft)
</script>

<template>
  <div class="plan-page" @input.capture="dirty = true" @change.capture="dirty = true">
    <RouterLink class="back-link" to="/execution">← 返回任务执行</RouterLink>
    <div class="page-heading">
      <div>
        <p class="eyebrow">MEMBER 6 · EXECUTION</p>
        <h1>任务计划草稿</h1>
        <p class="subtitle">任务编号 <strong>{{ taskId || '未提供' }}</strong></p>
      </div>
      <button type="button" :disabled="loading || saving" @click="loadDraft">重新载入</button>
    </div>

    <p v-if="message" class="status-message" :class="`is-${messageKind}`" role="status">{{ message }}</p>

    <section class="summary-card" aria-label="草稿状态">
      <div><span>状态</span><strong>{{ planId ? '编辑中' : '未创建' }}</strong></div>
      <div><span>计划编号</span><strong>{{ planId || '保存后生成' }}</strong></div>
      <div><span>计划版本</span><strong>{{ versionNo ?? '—' }}</strong></div>
      <div><span>并发锁</span><strong>{{ lockVersion }}</strong></div>
      <div><span>上次保存</span><strong>{{ updatedAt || '—' }}</strong></div>
    </section>

    <section class="editor-section">
      <div class="section-heading">
        <div><h2>计划点与样线</h2><p>坐标使用 WGS84，经度在前、纬度在后。地图绘制和范围包含校验待地图/任务上下文服务接入。</p></div>
        <button type="button" class="secondary" @click="addSite">添加计划点</button>
      </div>
      <article v-for="(site, index) in sites" :key="`${site.code}-${index}`" class="site-card">
        <div class="site-heading"><h3>计划点 {{ index + 1 }}</h3><button type="button" class="text-button" @click="removeSite(index)">删除</button></div>
        <div class="site-fields">
          <label>编号<input v-model.trim="site.code" maxlength="40" placeholder="如 P01" /></label>
          <label>名称<input v-model.trim="site.name" maxlength="120" placeholder="如 北坡样点" /></label>
          <label>类型<select v-model="site.siteType"><option value="POINT">样点</option><option value="LINE">样线</option></select></label>
          <label v-if="site.siteType === 'POINT'">到达半径（米）<input v-model.number="site.arrivalRadiusM" type="number" min="30" max="300" /></label>
          <label v-if="site.siteType === 'POINT'">定位误差上限（米）<input v-model.number="site.maxAccuracyM" type="number" min="0.1" step="0.1" /></label>
          <label>最低照片数<input v-model.number="site.minPhotos" type="number" min="0" max="20" /></label>
          <label>最低音频数<input v-model.number="site.minAudio" type="number" min="0" /></label>
          <label v-if="site.siteType === 'POINT'" class="check-label"><input v-model="site.mustVisit" type="checkbox" /> 必到样点</label>
          <label class="wide-field">几何数据（GeoJSON）<textarea v-model="site.geometryText" rows="4" spellcheck="false" /></label>
          <label class="wide-field">现场说明<input v-model="site.instructions" maxlength="1000" placeholder="可留空" /></label>
        </div>
      </article>
      <p v-if="sites.length === 0" class="empty-state">还没有计划点。草稿可先保存为空，发布前再补齐完整计划。</p>
    </section>

    <section class="drone-section">
      <div class="section-heading">
        <div><h2>无人机巡查计划</h2><p>当前字段结构待组内确认，草稿保存在 requirements.drone。发布时还需用服务端任务边界校验巡查区和起降点。</p></div>
        <label class="check-label"><input v-model="dronePlan.enabled" type="checkbox" />启用无人机巡查</label>
      </div>
      <div class="drone-grid">
        <label>巡查区（GeoJSON Polygon）<textarea v-model="dronePlan.surveyAreaText" rows="5" spellcheck="false" placeholder='{"type":"Polygon","coordinates":[...]}' /></label>
        <label>起飞点（GeoJSON Point）<textarea v-model="dronePlan.takeoffPointText" rows="5" spellcheck="false" placeholder='{"type":"Point","coordinates":[经度,纬度]}' /></label>
        <label>降落点（GeoJSON Point）<textarea v-model="dronePlan.landingPointText" rows="5" spellcheck="false" placeholder='{"type":"Point","coordinates":[经度,纬度]}' /></label>
        <label>影像要求（JSON 对象）<textarea v-model="dronePlan.imageRequirementsText" rows="5" spellcheck="false" placeholder="{}" /></label>
      </div>
    </section>

    <details class="advanced-section">
      <summary>计划快照 JSON（高级）</summary>
      <p>当前保存的是草稿内容。发布时必须以服务端任务、作业区和人员数据重新生成可信快照。</p>
      <div class="snapshot-grid">
        <label>区域快照<textarea v-model="snapshots.area" rows="8" spellcheck="false" /></label>
        <label>其他采集要求<textarea v-model="snapshots.requirements" rows="8" spellcheck="false" /></label>
        <label>任务快照<textarea v-model="snapshots.task" rows="8" spellcheck="false" /></label>
      </div>
    </details>

    <section class="history-section">
      <div class="section-heading"><div><h2>已发布版本</h2><p>已发布版本只读；发布需要成员1/5身份、任务锁定与绑定接口。</p></div><button type="button" class="secondary" :disabled="historyLoading" @click="loadVersions">刷新历史</button></div>
      <p v-if="historyMessage" class="history-message">{{ historyMessage }}</p>
      <p v-else-if="historyLoading" class="history-message">正在读取版本历史…</p>
      <p v-else-if="publishedVersions.length === 0" class="history-message">暂无已发布版本。</p>
      <div v-for="version in publishedVersions" :key="version.planId" class="version-row">
        <span>第 {{ version.versionNo }} 版 · 发布人 {{ version.publishedBy }} · {{ version.publishedAt }}</span>
        <button type="button" class="secondary" @click="openVersion(version.planId)">查看快照</button>
      </div>
      <pre v-if="selectedVersion" class="version-detail">{{ JSON.stringify(selectedVersion, null, 2) }}</pre>
    </section>

    <div class="save-bar">
      <span>{{ dirty ? '有未保存修改；请保存后再发布。' : '保存会递增并发锁；遇到 409 时请重新载入后再编辑。' }}</span>
      <button type="button" class="secondary" :disabled="loading || saving || publishing || !planId || dirty || publishedPlanId" @click="publish">{{ publishing ? '发布中…' : publishedPlanId ? '已发布' : '发布计划' }}</button>
      <button type="button" :disabled="loading || saving || publishedPlanId" @click="save">{{ saving ? '保存中…' : '保存草稿' }}</button>
    </div>
  </div>
</template>

<style scoped>
.plan-page{max-width:1120px}.back-link{display:inline-block;margin-bottom:14px;text-decoration:none}.page-heading,.section-heading,.site-heading,.save-bar{display:flex;align-items:center;justify-content:space-between;gap:16px}.page-heading{margin-bottom:18px}.eyebrow{margin:0;color:#65806d;font-size:12px;font-weight:700;letter-spacing:.12em}.page-heading h1{margin:2px 0}.subtitle,.section-heading p,.advanced-section p{margin:4px 0;color:#617166}.summary-card{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px;padding:16px;background:#fff;border:1px solid #dce6dd;border-radius:10px}.summary-card div{display:grid;gap:3px}.summary-card span{font-size:12px;color:#708075}.summary-card strong{overflow-wrap:anywhere;font-size:14px}.editor-section,.advanced-section{margin-top:24px;padding:18px;background:#fff;border:1px solid #dce6dd;border-radius:10px}.section-heading{align-items:flex-start}.section-heading h2{margin:0}.section-heading p{max-width:680px}.secondary{background:#eaf2eb;color:#225d3e;border:1px solid #c7d9ca}.site-card{margin-top:16px;padding:16px;border:1px solid #e0e8e1;border-radius:8px}.site-heading h3{margin:0;font-size:17px}.text-button{background:transparent;color:#9a3d35;padding:4px 8px}.site-fields,.snapshot-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px;margin-top:12px}.site-fields label,.snapshot-grid label{display:grid;gap:5px;font-size:13px;font-weight:600}.site-fields input,.site-fields select,.site-fields textarea,.snapshot-grid textarea{width:100%;padding:9px 10px;border:1px solid #cbd8ce;border-radius:5px;background:#fff;color:#24362d;font:inherit}.wide-field{grid-column:1/-1}.site-fields .check-label{display:flex;align-items:center;gap:8px}.check-label input{width:auto}.site-fields textarea,.snapshot-grid textarea{font-family:ui-monospace,Consolas,monospace;font-size:12px}.advanced-section summary{cursor:pointer;font-weight:700}.empty-state{padding:14px;background:#f6f8f6;color:#68766c;border-radius:6px}.status-message{padding:10px 14px;border-radius:6px;background:#edf2ee}.status-message.is-error{color:#842f2b;background:#fff0ef}.status-message.is-success{color:#1f643d;background:#ebf7ed}.save-bar{position:sticky;bottom:0;margin-top:18px;padding:12px 16px;background:rgba(255,255,255,.96);border:1px solid #dce6dd;border-radius:10px;box-shadow:0 4px 18px #193d2912}.save-bar span{color:#617166;font-size:13px}@media(max-width:760px){.site-fields,.snapshot-grid{grid-template-columns:1fr}.page-heading,.save-bar{align-items:flex-start;flex-direction:column}.save-bar button{width:100%}}
.drone-section{margin-top:24px;padding:18px;background:#fff;border:1px solid #dce6dd;border-radius:10px}.drone-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin-top:14px}.drone-grid label{display:grid;gap:5px;font-size:13px;font-weight:600}.drone-grid textarea{width:100%;padding:9px 10px;border:1px solid #cbd8ce;border-radius:5px;background:#fff;color:#24362d;font:12px ui-monospace,Consolas,monospace}.drone-section .check-label{display:flex;align-items:center;gap:8px}@media(max-width:760px){.drone-grid{grid-template-columns:1fr}}
.history-section{margin-top:24px;padding:18px;background:#fff;border:1px solid #dce6dd;border-radius:10px}.history-message{color:#617166;font-size:13px}.version-row{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:10px 0;border-top:1px solid #e5ece6}.version-row span{overflow-wrap:anywhere;font-size:13px}.version-detail{max-height:420px;overflow:auto;padding:12px;background:#f5f8f5;border-radius:6px;font-size:12px;white-space:pre-wrap;overflow-wrap:anywhere}.save-bar button:disabled{opacity:.5;cursor:not-allowed}
</style>
