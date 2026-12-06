<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  applyFieldException, getExecutionProgress, getFieldExceptions, recordPosition,
  reviewFieldException, startExecution
} from '../../api/execution/flights.js'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const progress = ref(null)
const exceptions = ref([])
const loading = ref(false)
const starting = ref(false)
const recording = ref(false)
const submittingException = ref(false)
const message = ref('')
const messageKind = ref('info')
const lastCheck = ref(null)
const form = reactive({ siteId: '', longitude: '', latitude: '', accuracyM: '', source: 'GPS', measuredAt: '' })
const exceptionForm = reactive({ exceptionType: 'ARRIVAL_BLOCKED', reason: '', waiveArrival: true, waiveMaterial: false })

const pointSites = computed(() => (progress.value?.sites ?? []).filter(site => site.siteType === 'POINT'))
const isRunning = computed(() => progress.value?.taskStatus === 'RUNNING')

function tell(text, kind = 'info') { message.value = text; messageKind.value = kind }
function toInputTime() { return new Date().toISOString() }

async function load() {
  if (!taskId.value) return tell('缺少任务编号。', 'error')
  loading.value = true
  try {
    progress.value = await getExecutionProgress(taskId.value)
    exceptions.value = await getFieldExceptions(taskId.value)
    if (!form.siteId && pointSites.value.length) form.siteId = pointSites.value.find(site => site.mustVisit)?.siteId || pointSites.value[0].siteId
    if (!form.measuredAt) form.measuredAt = toInputTime()
    tell('任务执行进度已更新。', 'success')
  } catch (error) {
    tell(error.message || '读取执行进度失败。', 'error')
  } finally {
    loading.value = false
  }
}

async function startTask() {
  if (starting.value) return
  starting.value = true
  try {
    await startExecution(taskId.value)
    tell('任务已开始，现场定位与核验入口已开放。', 'success')
    await load()
  } catch (error) {
    tell(error.message || '开始任务失败。', 'error')
  } finally {
    starting.value = false
  }
}

function captureLocation() {
  if (!navigator.geolocation) return tell('当前浏览器没有定位能力，请在手机小程序中获取GPS。', 'error')
  tell('正在获取设备位置…')
  navigator.geolocation.getCurrentPosition(position => {
    form.longitude = position.coords.longitude.toFixed(7)
    form.latitude = position.coords.latitude.toFixed(7)
    form.accuracyM = String(Math.round(position.coords.accuracy * 10) / 10)
    form.source = 'GPS'
    form.measuredAt = new Date(position.timestamp).toISOString()
    tell(`已获取GPS，定位误差约 ${form.accuracyM} 米。`, 'success')
  }, error => tell(`定位失败：${error.message || '请检查浏览器位置权限。'}`, 'error'), {
    enableHighAccuracy: true, timeout: 12000, maximumAge: 0
  })
}

function useDemoPosition() {
  if (taskId.value !== '9001') return
  form.longitude = '116.3050000'
  form.latitude = '40.0050000'
  form.accuracyM = '8'
  form.source = 'TEST'
  form.measuredAt = toInputTime()
  tell('已填入演示位置（TEST 来源）；真实任务应使用设备 GPS。')
}

async function savePosition() {
  if (recording.value || !form.longitude || !form.latitude) return tell('请先获取或填写经纬度。', 'error')
  recording.value = true
  try {
    lastCheck.value = await recordPosition(taskId.value, {
      longitude: Number(form.longitude), latitude: Number(form.latitude),
      accuracyM: form.accuracyM === '' ? null : Number(form.accuracyM),
      measuredAt: form.measuredAt || toInputTime(), source: form.source,
      siteId: form.siteId || null,
      originalPayload: { client: 'desktop-web', capturedAt: form.measuredAt, source: form.source }
    })
    tell(lastCheck.value.reason, lastCheck.value.result === 'PASSED' ? 'success' : 'info')
    await load()
  } catch (error) {
    tell(error.message || '保存定位失败。', 'error')
  } finally {
    recording.value = false
  }
}

async function submitException() {
  if (submittingException.value || !exceptionForm.reason.trim()) return tell('请填写例外原因。', 'error')
  submittingException.value = true
  try {
    await applyFieldException(taskId.value, {
      siteId: form.siteId || null,
      positionId: lastCheck.value?.positionId || null,
      ...exceptionForm
    })
    exceptionForm.reason = ''
    tell('例外申请已提交，等待负责人处理。', 'success')
    await load()
  } catch (error) {
    tell(error.message || '提交例外申请失败。', 'error')
  } finally {
    submittingException.value = false
  }
}

async function reviewException(item, decision) {
  const reviewNote = window.prompt(decision === 'APPROVED' ? '填写批准依据' : '填写退回原因')
  if (!reviewNote?.trim()) return
  try {
    await reviewFieldException(taskId.value, item.exceptionId, { decision, reviewNote })
    tell(decision === 'APPROVED' ? '例外申请已批准。' : '例外申请已拒绝。', 'success')
    await load()
  } catch (error) {
    tell(error.message || '处理例外申请失败。', 'error')
  }
}

onMounted(load)
</script>

<template>
  <main class="field-page">
    <RouterLink to="/execution">← 返回执行模块</RouterLink>
    <header class="page-head">
      <div><p class="eyebrow">MEMBER 6 · FIELD EXECUTION</p><h1>现场执行与 GPS 核验</h1><p>任务编号 <strong>{{ taskId }}</strong></p></div>
      <nav><RouterLink :to="`/execution/tasks/${taskId}/plan`">任务计划</RouterLink><RouterLink :to="`/execution/tasks/${taskId}/flights`">无人机架次</RouterLink></nav>
    </header>
    <p v-if="message" class="notice" :class="`is-${messageKind}`" role="status">{{ message }}</p>

    <section class="card progress-card">
      <div class="card-head"><div><h2>任务进度</h2><p>任务状态：<strong>{{ progress?.taskStatus || '载入中' }}</strong>　执行批次：{{ progress?.executionId || '尚未开始' }}</p></div><button :disabled="starting || isRunning" @click="startTask">{{ starting ? '正在开始…' : isRunning ? '执行中' : '开始任务执行' }}</button></div>
      <div v-if="progress" class="progress-meter"><span>必到样点 {{ progress.passedSiteCount }}/{{ progress.requiredSiteCount }} 已核验</span><div><i :style="{ width: `${progress.requiredSiteCount ? progress.passedSiteCount / progress.requiredSiteCount * 100 : 0}%` }" /></div></div>
      <div v-if="progress?.sites?.length" class="site-list">
        <article v-for="site in progress.sites" :key="site.siteId" class="site-row">
          <div><strong>{{ site.code }} · {{ site.name }}</strong><p>{{ site.siteType === 'POINT' ? '样点' : '样线' }}{{ site.mustVisit ? ' · 必到' : '' }}</p></div>
          <span class="result-pill" :class="`result-${site.arrivalResult?.toLowerCase()}`">{{ site.arrivalResult === 'PASSED' ? '已通过' : site.arrivalResult === 'FAILED' ? '未通过' : '未核验' }}</span>
          <small v-if="site.lastDistanceM != null">距离 {{ site.lastDistanceM }} 米</small>
        </article>
      </div>
      <p v-else class="muted">先发布计划，计划中的样点会显示在这里。</p>
    </section>

    <section class="card">
      <h2>记录当前位置并核验到达</h2>
      <p class="muted">服务端保存定位证据，并根据任务边界、样点半径和定位误差自动判定。用户编号和执行批次由服务端读取。</p>
      <div class="location-tools">
        <button :disabled="!isRunning" @click="captureLocation">获取设备 GPS</button>
        <button v-if="taskId === '9001'" class="secondary" :disabled="!isRunning" @click="useDemoPosition">填入演示坐标</button>
      </div>
      <div class="form-grid">
        <label>核验样点<select v-model="form.siteId"><option value="">只保存定位，不核验样点</option><option v-for="site in pointSites" :key="site.siteId" :value="site.siteId">{{ site.code }} · {{ site.name }}{{ site.mustVisit ? '（必到）' : '' }}</option></select></label>
        <label>定位来源<select v-model="form.source"><option value="GPS">设备 GPS</option><option value="MANUAL">人工录入</option><option v-if="taskId === '9001'" value="TEST">本地演示坐标</option></select></label>
        <label>经度<input v-model.trim="form.longitude" type="number" step="0.0000001" min="-180" max="180" /></label>
        <label>纬度<input v-model.trim="form.latitude" type="number" step="0.0000001" min="-90" max="90" /></label>
        <label>定位误差（米）<input v-model.trim="form.accuracyM" type="number" min="0" step="0.1" /></label>
      </div>
      <button class="save-button" :disabled="recording || !isRunning" @click="savePosition">{{ recording ? '正在保存…' : '保存定位并核验' }}</button>
      <article v-if="lastCheck" class="check-result" :class="lastCheck.result === 'PASSED' ? 'passed' : 'failed'"><strong>{{ lastCheck.result === 'PASSED' ? '到达核验通过' : lastCheck.result === 'FAILED' ? '到达核验未通过' : '定位已记录' }}</strong><p>{{ lastCheck.reason }}</p><small>距离 {{ lastCheck.distanceM ?? '—' }} 米 · 精度 {{ lastCheck.accuracyM ?? '未知' }} 米 · 来源 {{ lastCheck.source }}</small></article>
    </section>

    <section class="card">
      <h2>现场例外申请</h2><p class="muted">遇到无法到点、天气影响或材料不足时提交说明，负责人审核后留痕。</p>
      <form class="form-grid" @submit.prevent="submitException">
        <label>例外类型<select v-model="exceptionForm.exceptionType"><option value="ARRIVAL_BLOCKED">无法到达</option><option value="SITE_UNREACHABLE">样点无法进入</option><option value="WEATHER">天气原因</option><option value="MATERIAL_SHORTAGE">材料不足</option><option value="OTHER">其他</option></select></label>
        <label class="full">原因<textarea v-model.trim="exceptionForm.reason" required maxlength="2000" rows="3" placeholder="描述现场情况和处理建议" /></label>
        <label class="check"><input v-model="exceptionForm.waiveArrival" type="checkbox" />申请豁免到达要求</label>
        <label class="check"><input v-model="exceptionForm.waiveMaterial" type="checkbox" />申请豁免材料要求</label>
        <button :disabled="submittingException || !isRunning">{{ submittingException ? '提交中…' : '提交例外申请' }}</button>
      </form>
    </section>

    <section class="card">
      <h2>例外审核记录</h2>
      <p v-if="!exceptions.length" class="muted">暂无例外申请。</p>
      <article v-for="item in exceptions" :key="item.exceptionId" class="exception-row">
        <div><strong>{{ item.exceptionType }} · {{ item.status }}</strong><p>{{ item.reason }}</p><small>申请人 {{ item.applicantId }} · {{ item.createdAt }}</small><p v-if="item.reviewNote" class="review-note">处理意见：{{ item.reviewNote }}</p></div>
        <div v-if="item.status === 'PENDING'" class="review-actions"><button class="secondary" @click="reviewException(item, 'APPROVED')">批准</button><button class="danger" @click="reviewException(item, 'REJECTED')">拒绝</button></div>
      </article>
    </section>
    <p class="demo-note" v-if="taskId === '9001'">本地演示任务：TEST 坐标和复核权限只在显式启用 `member6-demo` 配置后可用。</p>
  </main>
</template>

<style scoped>
.field-page{max-width:1000px}.field-page>a{text-decoration:none}.page-head,.card-head,.site-row,.exception-row{display:flex;align-items:center;justify-content:space-between;gap:16px}.page-head{margin:18px 0}.page-head h1{margin:3px 0}.page-head p{margin:4px 0;color:#617166}.page-head nav{display:flex;gap:10px;flex-wrap:wrap}.page-head nav a{padding:8px 12px;border-radius:6px;background:#eaf2eb;color:#225d3e;text-decoration:none}.eyebrow{font-size:12px;color:#65806d;font-weight:700;letter-spacing:.12em}.card{margin:16px 0;padding:18px;background:#fff;border:1px solid #dce6dd;border-radius:10px}.card h2{margin:0 0 6px}.muted{color:#617166;font-size:13px;line-height:1.6}.progress-meter{margin:12px 0}.progress-meter>div{height:9px;margin-top:7px;background:#e8eee9;border-radius:8px;overflow:hidden}.progress-meter i{display:block;height:100%;background:#34814d}.site-row,.exception-row{padding:12px 0;border-top:1px solid #e3ebe4}.site-row p,.exception-row p{margin:4px 0;color:#617166}.site-row small,.exception-row small{font-size:12px;color:#718075}.result-pill{padding:4px 9px;border-radius:999px;background:#edf1ed;font-size:12px}.result-passed{background:#e2f3e6;color:#21653a}.result-failed{background:#fff0ed;color:#9a3d35}.location-tools{display:flex;gap:9px;flex-wrap:wrap}.secondary{background:#eaf2eb;color:#225d3e}.form-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin-top:12px}.form-grid label{display:grid;gap:6px;font-size:13px;font-weight:600}.form-grid input,.form-grid select,.form-grid textarea{box-sizing:border-box;width:100%;padding:10px;border:1px solid #cbd8ce;border-radius:5px;font:inherit}.form-grid .full{grid-column:1/-1}.form-grid .check{display:flex;align-items:center;gap:8px}.form-grid .check input{width:auto}.save-button{margin-top:12px}.check-result{margin-top:14px;padding:13px;border-radius:8px}.check-result p{margin:5px 0}.check-result small{color:#617166}.check-result.passed{background:#e9f6eb}.check-result.failed{background:#fff1ee}.review-actions{display:flex;gap:8px}.danger{background:#fbe9e7;color:#92372f}.review-note{color:#375d43!important}.notice{padding:11px;border-radius:6px;background:#edf2ee}.notice.is-error{background:#fff0ef;color:#842f2b}.notice.is-success{background:#ebf7ed;color:#1f643d}.demo-note{font-size:12px;color:#7a6a4b}@media(max-width:720px){.page-head,.card-head{align-items:flex-start;flex-direction:column}.form-grid{grid-template-columns:1fr}.form-grid .full{grid-column:auto}.site-row,.exception-row{align-items:flex-start;flex-direction:column}}
</style>
