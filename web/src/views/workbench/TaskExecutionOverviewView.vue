<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fieldwork } from '../../api/fieldwork/index.js'
import { getExecutionProgress, getFlightRecords, getTaskMedia } from '../../api/execution/flights.js'
import { getSubmissions } from '../../api/execution/submission.js'
import MediaAudioPlayer from '../../components/common/MediaAudioPlayer.vue'

const route = useRoute()
const router = useRouter()
const tasks = ref([])
const rows = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 10
const keyword = ref('')
const status = ref('')
const loading = ref(false)
const exporting = ref(false)
const error = ref('')
const openTaskId = ref('')
const method = computed(() => ['GROUND', 'DRONE'].includes(route.query.method) ? String(route.query.method) : '')

const STATUS = {
  DRAFT: '草稿', PENDING_ACCEPT: '待接收', PENDING_START: '待开始', RUNNING: '进行中',
  PENDING_REVIEW: '待验收', NEEDS_CORRECTION: '需补正', COMPLETED: '已完成',
  CANCELLED: '已取消', ARCHIVED: '已归档'
}
const METHOD = { GROUND: '地面调查', DRONE: '无人机巡查' }
const pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

function queryFor(targetPage, size = pageSize) {
  const query = new URLSearchParams({ page: String(targetPage), pageSize: String(size) })
  if (keyword.value.trim()) query.set('keyword', keyword.value.trim())
  if (status.value) query.set('status', status.value)
  if (method.value) query.set('method', method.value)
  return query
}

async function enrich(task) {
  const [progress, flights, submissions, media] = await Promise.allSettled([
    getExecutionProgress(task.id), getFlightRecords(task.id), getSubmissions(task.id), getTaskMedia(task.id)
  ])
  const value = result => result.status === 'fulfilled' ? result.value : null
  return {
    ...task,
    progress: value(progress),
    flights: value(flights) || [],
    submissions: value(submissions) || [],
    media: value(media) || []
  }
}

async function load(targetPage = 1) {
  loading.value = true
  error.value = ''
  try {
    const result = await fieldwork('/tasks?' + queryFor(targetPage))
    tasks.value = result.items || []
    total.value = result.total || 0
    page.value = result.page || targetPage
    rows.value = await Promise.all(tasks.value.map(enrich))
  } catch (exception) { error.value = exception.message || '读取任务执行概览失败。' }
  finally { loading.value = false }
}

async function search() { await load(1) }
function selectMethod(event) {
  const value = event.target.value
  router.replace({ path: '/workbench/task-overview', query: { ...route.query, method: value || undefined } })
}
watch(method, () => load(1))
onMounted(() => load(1))

function formatDate(value) {
  return value ? new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(value)) : '—'
}
function mediaKind(item) { return item.mimeType?.startsWith('audio/') ? '音频' : '照片' }
function csvCell(value) { return `"${String(value ?? '').replaceAll('"', '""')}"` }

async function loadAllForExport() {
  const first = await fieldwork('/tasks?' + queryFor(1, 100))
  const allTasks = [...(first.items || [])]
  const pageCount = Math.ceil((first.total || 0) / 100)
  for (let current = 2; current <= pageCount; current++) {
    const next = await fieldwork('/tasks?' + queryFor(current, 100))
    allTasks.push(...(next.items || []))
  }
  const allRows = []
  for (let start = 0; start < allTasks.length; start += 5) {
    allRows.push(...await Promise.all(allTasks.slice(start, start + 5).map(enrich)))
  }
  return allRows
}

async function exportCsv() {
  if (exporting.value) return
  exporting.value = true
  error.value = ''
  try {
    const allRows = await loadAllForExport()
    const header = ['任务编号', '任务名称', '执行方式', '状态', '计划开始日期', '必到点已通过', '必到点总数', '架次数', '提交次数', '媒体数量', '媒体文件']
    const records = allRows.map(row => [
      row.taskNo, row.name, METHOD[row.method] || row.method, STATUS[row.status] || row.status,
      formatDate(row.startsAt), row.progress?.passedSiteCount ?? '', row.progress?.requiredSiteCount ?? '',
      row.flights.length, row.submissions.length, row.media.length,
      row.media.map(item => `${item.originalName} (${mediaKind(item)})`).join('；')
    ])
    const csv = '\uFEFF' + [header, ...records].map(record => record.map(csvCell).join(',')).join('\r\n')
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = `任务执行概览_${new Date().toISOString().slice(0, 10)}.csv`
    anchor.click()
    URL.revokeObjectURL(url)
  } catch (exception) { error.value = exception.message || '导出任务执行数据失败。' }
  finally { exporting.value = false }
}
</script>

<template>
  <div class="wb-page task-overview-page">
    <header class="wb-page-head">
      <div>
        <p class="eyebrow">TASK EXECUTION OVERVIEW</p>
        <h1>任务执行概览</h1>
        <p class="wb-page-desc">查看授权范围内的任务进度、架次、成果提交，以及关联的照片和音频。媒体原件保存在平台文件存储中。</p>
      </div>
      <button type="button" class="wb-btn" :disabled="exporting || loading" @click="exportCsv">{{ exporting ? '正在汇总并导出…' : '导出筛选结果 CSV' }}</button>
    </header>

    <nav class="task-module-tabs" aria-label="任务模块">
      <RouterLink to="/workbench/task-overview" :class="{ active: !method }">执行概览</RouterLink>
      <RouterLink to="/workbench/tasks?method=GROUND">地面调查</RouterLink>
      <RouterLink to="/workbench/tasks?method=DRONE">无人机巡查</RouterLink>
    </nav>

    <form class="task-overview-filters" @submit.prevent="search">
      <input v-model.trim="keyword" aria-label="任务关键词" placeholder="搜索任务编号或名称" />
      <select v-model="status" aria-label="任务状态">
        <option value="">全部状态</option>
        <option v-for="(label, code) in STATUS" :key="code" :value="code">{{ label }}</option>
      </select>
      <select :value="method" aria-label="执行方式" @change="selectMethod">
        <option value="">全部执行方式</option><option value="GROUND">地面调查</option><option value="DRONE">无人机巡查</option>
      </select>
      <button type="submit" class="wb-btn">查询</button>
      <span>共 {{ total }} 项</span>
    </form>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" class="wb-loading">正在汇总任务进度和媒体…</p>

    <section v-else class="panel task-overview-table-wrap">
      <table class="wb-table task-overview-table">
        <thead><tr><th>任务</th><th>执行方式</th><th>当前状态</th><th>执行进度</th><th>架次</th><th>成果提交</th><th>媒体</th><th>查看</th></tr></thead>
        <tbody>
          <template v-for="row in rows" :key="row.id">
            <tr>
              <td><strong>{{ row.taskNo }}</strong><small>{{ row.name }}</small></td>
              <td>{{ METHOD[row.method] || row.method }}</td>
              <td><span class="tag">{{ STATUS[row.status] || row.status }}</span></td>
              <td>{{ row.progress?.passedSiteCount ?? 0 }} / {{ row.progress?.requiredSiteCount ?? 0 }} 个必到点</td>
              <td>{{ row.flights.length }}</td>
              <td>{{ row.submissions.length }}</td>
              <td>{{ row.media.length }}</td>
              <td class="row-links">
                <button
                  type="button"
                  class="media-toggle"
                  :class="{ 'is-open': openTaskId === String(row.id) }"
                  :aria-expanded="openTaskId === String(row.id)"
                  :aria-controls="`task-media-${row.id}`"
                  @click="openTaskId = openTaskId === String(row.id) ? '' : String(row.id)"
                >
                  <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
                    <path d="M2 10s2.9-5 8-5 8 5 8 5-2.9 5-8 5-8-5-8-5Z" />
                    <circle cx="10" cy="10" r="2.2" />
                  </svg>
                  <span>{{ openTaskId === String(row.id) ? '收起媒体' : '查看媒体' }}</span>
                </button>
                <RouterLink :to="`/execution/tasks/${row.id}/acceptance`">执行详情</RouterLink>
              </td>
            </tr>
            <tr v-if="openTaskId === String(row.id)" class="task-media-row">
              <td colspan="8">
                <div :id="`task-media-${row.id}`" class="task-media-panel">
                  <strong>{{ row.taskNo }} · 关联媒体</strong>
                  <div v-if="row.media.length" class="task-media-grid">
                    <article v-for="item in row.media" :key="item.fileId">
                      <img v-if="item.mimeType?.startsWith('image/')" :src="item.contentUrl" :alt="item.originalName" />
                      <MediaAudioPlayer v-else-if="item.mimeType?.startsWith('audio/')" :src="item.contentUrl" :label="item.originalName" />
                      <div class="task-media-meta"><span>{{ item.originalName }}</span><small>{{ mediaKind(item) }} · {{ item.sourceLabel || (item.targetType === 'FLIGHT_RECORD' ? '架次' : '成果提交') }} · {{ item.usageCode }}</small><a :href="item.contentUrl" target="_blank" rel="noopener">打开原始文件</a></div>
                    </article>
                  </div>
                  <p v-else class="panel-empty">暂无关联照片或音频。作业人员可在架次或成果提交页面上传。</p>
                </div>
              </td>
            </tr>
          </template>
          <tr v-if="!rows.length"><td colspan="8" class="panel-empty">暂无符合条件的任务</td></tr>
        </tbody>
      </table>
      <div class="pager"><span>第 {{ page }} / {{ pages }} 页</span><button type="button" :disabled="page <= 1" @click="load(page - 1)">上一页</button><button type="button" :disabled="page >= pages" @click="load(page + 1)">下一页</button></div>
    </section>
  </div>
</template>

<style scoped>
.task-module-tabs{display:flex;gap:8px;flex-wrap:wrap;padding:7px;border:1px solid #e4eae3;border-radius:11px;background:#fff}.task-module-tabs a{padding:8px 12px;border-radius:8px;color:#64766a;font-size:11px;text-decoration:none}.task-module-tabs a:hover,.task-module-tabs a.active{background:#eaf2e9;color:#2d6340;font-weight:700}.task-overview-filters{display:flex;align-items:center;gap:9px;flex-wrap:wrap;padding:12px;border:1px solid #e5eae4;border-radius:11px;background:#fff}.task-overview-filters input,.task-overview-filters select{min-height:36px;padding:7px 10px;border:1px solid #dce4dc;border-radius:8px;background:#fff;color:#45594a;font-size:11px}.task-overview-filters input{min-width:220px}.task-overview-filters>span{margin-left:auto;color:#829087;font-size:10px}.task-overview-table-wrap{overflow:auto}.task-overview-table{min-width:900px}.task-overview-table td:first-child strong,.task-overview-table td:first-child small{display:block}.task-overview-table td:first-child small{margin-top:3px;color:#87938b;font-size:10px}.task-media-row>td{padding:0!important;background:#fafcf9}.task-media-panel{display:grid;gap:11px;padding:15px 18px}.task-media-panel>strong{color:#385541;font-size:12px}.task-media-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(210px,1fr));gap:10px}.task-media-grid article{overflow:hidden;border:1px solid #e4eae3;border-radius:9px;background:#fff}.task-media-grid img{width:100%;height:145px;object-fit:cover;background:#f0f3ef}.task-media-grid audio{width:calc(100% - 18px);margin:12px 9px}.task-media-meta{display:grid;gap:5px;padding:9px}.task-media-meta span{overflow-wrap:anywhere;color:#44594a;font-size:10px;font-weight:600}.task-media-meta small,.task-media-meta a{color:#829087;font-size:9px}.task-media-meta a{color:#34724a}.task-overview-page .pager{display:flex;justify-content:flex-end;align-items:center;gap:9px;padding:12px;color:#89958d;font-size:10px}.task-overview-page .pager button{padding:6px 9px;border:1px solid #dfe7df;border-radius:7px;background:#fff;color:#4b6652;font-size:10px}.task-overview-page .pager button:disabled{opacity:.45}@media(max-width:650px){.task-overview-filters>*{width:100%}.task-overview-filters>span{margin:0}.task-media-grid{grid-template-columns:1fr}}
.task-overview-table .row-links{gap:9px;white-space:nowrap}
.media-toggle{display:inline-flex;align-items:center;justify-content:center;gap:7px;min-height:34px;padding:7px 11px;border:1px solid #d7e5d9;border-radius:9px;background:#f8fbf8;color:#2f6843;font:inherit;font-size:11px;font-weight:650;white-space:nowrap;cursor:pointer;transition:background-color .16s ease,border-color .16s ease,box-shadow .16s ease}
.media-toggle svg{width:15px;height:15px;flex:none;stroke:currentColor;stroke-width:1.7;stroke-linecap:round;stroke-linejoin:round}
.media-toggle:hover{border-color:#a9c9b0;background:#edf6ee;color:#245c38}
.media-toggle.is-open{border-color:#b5d0bb;background:#e8f3e9;color:#245c38}
.media-toggle:focus-visible{outline:3px solid #c8dfcc;outline-offset:2px}
</style>
