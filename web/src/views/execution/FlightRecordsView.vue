<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { createFlightRecord, getFlightRecords, startExecution } from '../../api/execution/flights.js'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId || ''))
const loading = ref(false)
const saving = ref(false)
const starting = ref(false)
const message = ref('')
const messageKind = ref('info')
const flights = ref([])
const form = reactive({ flightNo: '', startedAt: '', endedAt: '', description: '', exceptionNote: '' })

function tell(value, kind = 'info') { message.value = value; messageKind.value = kind }

async function loadFlights() {
  if (!taskId.value) return tell('缺少任务编号。', 'error')
  loading.value = true
  try {
    flights.value = await getFlightRecords(taskId.value)
    tell(`已读取 ${flights.value.length} 条架次记录。`, 'success')
  } catch (error) {
    flights.value = []
    tell(error.message || '读取架次记录失败。', 'error')
  } finally {
    loading.value = false
  }
}

async function startTask() {
  if (starting.value || !taskId.value) return
  starting.value = true
  try {
    const execution = await startExecution(taskId.value)
    tell(`执行已开始，批次 ${execution.executionId}。`, 'success')
    await loadFlights()
  } catch (error) {
    tell(error.message || '开始执行失败。', 'error')
  } finally {
    starting.value = false
  }
}

async function saveFlight() {
  if (saving.value || loading.value || !taskId.value) return
  saving.value = true
  try {
    await createFlightRecord(taskId.value, { ...form })
    Object.assign(form, { flightNo: '', startedAt: '', endedAt: '', description: '', exceptionNote: '' })
    tell('架次记录已保存。', 'success')
    await loadFlights()
  } catch (error) {
    tell(error.message || '保存架次记录失败。', 'error')
  } finally {
    saving.value = false
  }
}

onMounted(loadFlights)
</script>

<template>
  <main class="flights-page">
    <RouterLink to="/execution">← 返回执行模块</RouterLink>
    <header><div><p class="eyebrow">MEMBER 6 · DRONE FLIGHTS</p><h1>无人机架次记录</h1><p>任务编号 <strong>{{ taskId }}</strong></p><nav class="page-links"><RouterLink :to="`/execution/tasks/${taskId}/plan`">任务计划</RouterLink><RouterLink :to="`/execution/tasks/${taskId}/field`">现场执行</RouterLink></nav></div><button class="secondary" :disabled="loading" @click="loadFlights">刷新</button></header>
    <p class="notice" :class="`is-${messageKind}`" role="status">{{ message }}</p>
    <section class="card">
      <div class="section-head"><div><h2>执行批次</h2><p>开始前需有已发布计划，且任务服务确认当前用户已获准执行。</p></div><button :disabled="starting" @click="startTask">{{ starting ? '正在开始…' : '开始任务执行' }}</button></div>
    </section>
    <section class="card">
      <h2>登记已完成架次</h2>
      <p>执行编号、操作人和任务归属由服务端确定。影像文件关联待公共文件服务接入。</p>
      <form class="flight-form" @submit.prevent="saveFlight">
        <label>架次编号<input v-model.trim="form.flightNo" required maxlength="48" placeholder="如 F01" /></label>
        <label>开始时间<input v-model="form.startedAt" required type="datetime-local" step="1" /></label>
        <label>结束时间<input v-model="form.endedAt" required type="datetime-local" step="1" /></label>
        <label class="wide">现场说明<textarea v-model.trim="form.description" required maxlength="4000" rows="4" /></label>
        <label class="wide">异常说明（可选）<textarea v-model.trim="form.exceptionNote" maxlength="4000" rows="3" /></label>
        <button :disabled="saving || loading">{{ saving ? '保存中…' : '保存架次' }}</button>
      </form>
    </section>
    <section class="card">
      <h2>架次历史</h2>
      <p v-if="flights.length === 0" class="empty">当前没有架次记录。</p>
      <article v-for="flight in flights" :key="flight.flightId" class="flight-row">
        <header><strong>{{ flight.flightNo }}</strong><span>操作人 {{ flight.operatorId }}</span></header>
        <p>{{ flight.startedAt }} — {{ flight.endedAt }}</p>
        <p>{{ flight.description }}</p>
        <p v-if="flight.exceptionNote" class="exception">异常：{{ flight.exceptionNote }}</p>
      </article>
    </section>
  </main>
</template>

<style scoped>
.flights-page{max-width:960px}.flights-page>a{text-decoration:none}.flights-page>header,.section-head,.flight-row header{display:flex;align-items:center;justify-content:space-between;gap:16px}.flights-page>header{margin:18px 0}.eyebrow{margin:0;color:#65806d;font-size:12px;font-weight:700;letter-spacing:.12em}.flights-page h1{margin:3px 0}.flights-page h2{margin:0}.page-links{display:flex;gap:14px;font-size:13px}.card{margin:16px 0;padding:18px;background:#fff;border:1px solid #dce6dd;border-radius:10px}.card p{color:#617166}.flight-form{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}.flight-form label{display:grid;gap:6px;font-size:13px;font-weight:600}.flight-form input,.flight-form textarea{width:100%;box-sizing:border-box;padding:10px;border:1px solid #cbd8ce;border-radius:5px;font:inherit}.wide{grid-column:1/-1}.flight-row{padding:14px 0;border-top:1px solid #e1e9e2}.flight-row p{margin:6px 0}.flight-row header span{font-size:12px;color:#617166}.exception{color:#9a3d35!important}.notice{padding:11px;background:#edf2ee;border-radius:6px}.notice.is-error{background:#fff0ef;color:#842f2b}.notice.is-success{background:#ebf7ed;color:#1f643d}.empty{padding:12px;background:#f6f8f6;border-radius:6px}.secondary{background:#eaf2eb;color:#225d3e}@media(max-width:680px){.flight-form{grid-template-columns:1fr}.wide{grid-column:auto}.flights-page>header,.section-head{align-items:flex-start;flex-direction:column}}
</style>
