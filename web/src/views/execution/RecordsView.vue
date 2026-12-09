<script setup>
import { computed, ref, watch } from 'vue'
import { createRecord, deleteRecord, listRecords, updateRecord } from '../../api/execution/records.js'

// 字段名和类型对应后端 ExecutionService 允许写入的字段。
const tables = [
  {
    name: 'task_plan', label: '计划草稿与版本', hint: '任务的计划快照和发布状态',
    fields: [
      { name: 'task_id', label: '任务 ID', type: 'number', required: true },
      { name: 'status', label: '状态', type: 'text', default: 'DRAFT' },
      { name: 'lock_version', label: '锁版本', type: 'number', default: 0 },
      { name: 'version_no', label: '计划版本号', type: 'number', required: true, default: 1 },
      { name: 'area_snapshot', label: '区域快照', type: 'json', required: true },
      { name: 'requirements', label: '采集要求', type: 'json', required: true },
      { name: 'task_snapshot', label: '任务快照', type: 'json', required: true },
      { name: 'published_by', label: '发布人 ID', type: 'number' },
      { name: 'published_at', label: '发布时间', type: 'datetime' }
    ]
  },
  {
    name: 'plan_site', label: '计划点与样线', hint: '计划内的点位或无人机样线',
    fields: [
      { name: 'plan_id', label: '计划 ID', type: 'number', required: true },
      { name: 'code', label: '编号', type: 'text', required: true },
      { name: 'name', label: '名称', type: 'text', required: true },
      { name: 'site_type', label: '类型 POINT / LINE', type: 'text', required: true, default: 'POINT' },
      { name: 'order_no', label: '顺序号', type: 'number', required: true, default: 1 },
      { name: 'geometry', label: '坐标几何 JSON', type: 'json', required: true },
      { name: 'must_visit', label: '是否必到', type: 'boolean', default: true },
      { name: 'arrival_radius_m', label: '到达半径（米）', type: 'number', default: 50 },
      { name: 'max_accuracy_m', label: '最大定位误差（米）', type: 'number', default: 30 },
      { name: 'min_photos', label: '最低照片数', type: 'number', default: 1 },
      { name: 'min_audio', label: '最低音频数', type: 'number', default: 0 },
      { name: 'instructions', label: '现场说明', type: 'text' }
    ]
  },
  {
    name: 'field_execution', label: '现场执行批次', hint: '某任务按一个计划版本开始的一次执行',
    fields: [
      { name: 'task_id', label: '任务 ID', type: 'number', required: true },
      { name: 'plan_id', label: '计划 ID', type: 'number', required: true },
      { name: 'started_by', label: '执行人 ID', type: 'number', required: true },
      { name: 'started_at', label: '开始时间', type: 'datetime', required: true },
      { name: 'ended_at', label: '结束时间', type: 'datetime' },
      { name: 'summary', label: '现场总结', type: 'text' }
    ]
  },
  {
    name: 'position_record', label: '定位记录', hint: '原始定位和可选的人工修正值',
    fields: [
      { name: 'execution_id', label: '执行批次 ID', type: 'number', required: true },
      { name: 'user_id', label: '定位人 ID', type: 'number', required: true },
      { name: 'raw_longitude', label: '原始经度', type: 'number', required: true },
      { name: 'raw_latitude', label: '原始纬度', type: 'number', required: true },
      { name: 'measured_at', label: '定位时间', type: 'datetime', required: true },
      { name: 'accuracy_m', label: '精度（米）', type: 'number' },
      { name: 'source', label: '来源 GPS / SYSTEM / MAP / MANUAL / TEST', type: 'text', required: true, default: 'TEST' },
      { name: 'coordinate_system', label: '坐标系', type: 'text', required: true, default: 'WGS84' },
      { name: 'original_payload', label: '原始定位数据 JSON', type: 'json' },
      { name: 'corrected_longitude', label: '修正经度', type: 'number' },
      { name: 'corrected_latitude', label: '修正纬度', type: 'number' },
      { name: 'correction_reason', label: '修正原因', type: 'text' }
    ]
  },
  {
    name: 'arrival_check', label: '到达核验', hint: '位置是否在范围内、是否满足精度和到达要求',
    fields: [
      { name: 'execution_id', label: '执行批次 ID', type: 'number', required: true },
      { name: 'site_id', label: '计划点 ID', type: 'number', required: true },
      { name: 'position_id', label: '定位记录 ID', type: 'number', required: true },
      { name: 'distance_m', label: '到点距离（米）', type: 'number', required: true },
      { name: 'inside_scope', label: '在任务范围内', type: 'boolean', required: true },
      { name: 'accuracy_ok', label: '定位精度满足', type: 'boolean', required: true },
      { name: 'result', label: '结果 PASSED / FAILED', type: 'text', required: true, default: 'FAILED' },
      { name: 'reason', label: '判定原因', type: 'text', required: true }
    ]
  },
  {
    name: 'field_exception', label: '现场例外', hint: '补位、越界、跳点或材料不足的处理记录',
    fields: [
      { name: 'execution_id', label: '执行批次 ID', type: 'number', required: true },
      { name: 'site_id', label: '计划点 ID', type: 'number' },
      { name: 'position_id', label: '定位记录 ID', type: 'number' },
      { name: 'applicant_id', label: '申请人 ID', type: 'number', required: true },
      { name: 'exception_type', label: '例外类型', type: 'text', required: true },
      { name: 'reason', label: '原因', type: 'text', required: true },
      { name: 'waive_arrival', label: '申请豁免到达', type: 'boolean', default: false },
      { name: 'waive_material', label: '申请豁免材料', type: 'boolean', default: false },
      { name: 'status', label: '状态 PENDING / APPROVED / REJECTED', type: 'text', default: 'PENDING' },
      { name: 'reviewer_id', label: '审核人 ID', type: 'number' },
      { name: 'review_note', label: '审核意见', type: 'text' },
      { name: 'reviewed_at', label: '审核时间', type: 'datetime' }
    ]
  },
  {
    name: 'task_submission', label: '成果提交', hint: '执行人员提交的一次成果快照',
    fields: [
      { name: 'execution_id', label: '执行批次 ID', type: 'number', required: true },
      { name: 'submitted_by', label: '提交人 ID', type: 'number', required: true },
      { name: 'submission_no', label: '提交批次号', type: 'number', required: true, default: 1 },
      { name: 'summary', label: '现场总结', type: 'text', required: true },
      { name: 'result_snapshot', label: '成果快照 JSON', type: 'json', required: true },
      { name: 'status', label: '状态 PENDING / RETURNED / APPROVED', type: 'text', default: 'PENDING' }
    ]
  },
  {
    name: 'task_acceptance', label: '成果验收', hint: '管理者对一次成果提交的验收结论',
    fields: [
      { name: 'submission_id', label: '提交记录 ID', type: 'number', required: true },
      { name: 'reviewer_id', label: '验收人 ID', type: 'number', required: true },
      { name: 'decision', label: '结论 APPROVE / RETURN', type: 'text', required: true },
      { name: 'opinion', label: '验收意见', type: 'text', required: true },
      { name: 'check_snapshot', label: '核验快照 JSON', type: 'json', required: true }
    ]
  },
  {
    name: 'flight_record', label: '无人机架次', hint: '无人机任务的每次执行和现场说明',
    fields: [
      { name: 'execution_id', label: '执行批次 ID', type: 'number', required: true },
      { name: 'operator_id', label: '执行人 ID', type: 'number', required: true },
      { name: 'flight_no', label: '架次编号', type: 'text', required: true },
      { name: 'started_at', label: '开始时间', type: 'datetime', required: true },
      { name: 'ended_at', label: '结束时间', type: 'datetime' },
      { name: 'description', label: '现场说明', type: 'text', required: true },
      { name: 'exception_note', label: '异常说明', type: 'text' }
    ]
  }
]

const activeTableName = ref(tables[0].name)
const rows = ref([])
const loading = ref(false)
const saving = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const searchText = ref('')
const page = ref(1)
const pageSize = 10
const dialogOpen = ref(false)
const editingId = ref(null)
const formValues = ref({})

const activeTable = computed(() => tables.find(item => item.name === activeTableName.value) || tables[0])
const filteredRows = computed(() => {
  const query = searchText.value.trim().toLowerCase()
  if (!query) return rows.value
  return rows.value.filter(row => JSON.stringify(row).toLowerCase().includes(query))
})
const pageCount = computed(() => Math.max(1, Math.ceil(filteredRows.value.length / pageSize)))
const pageRows = computed(() => filteredRows.value.slice((page.value - 1) * pageSize, page.value * pageSize))
const columns = computed(() => {
  if (rows.value.length) return Object.keys(rows.value[0]).slice(0, 6)
  return ['id', ...activeTable.value.fields.slice(0, 5).map(field => field.name)]
})
const visibleRange = computed(() => {
  if (!filteredRows.value.length) return '0 条'
  const start = (page.value - 1) * pageSize + 1
  return `${start}–${Math.min(page.value * pageSize, filteredRows.value.length)} 条`
})

watch(activeTableName, () => {
  page.value = 1
  searchText.value = ''
  closeDialog()
  loadRows()
})
watch(searchText, () => { page.value = 1 })

async function loadRows() {
  loading.value = true
  errorMessage.value = ''
  successMessage.value = ''
  try {
    const data = await listRecords(activeTableName.value)
    rows.value = Array.isArray(data) ? data : []
    page.value = Math.min(page.value, pageCount.value)
  } catch (error) {
    rows.value = []
    errorMessage.value = error.message || '读取记录失败。'
  } finally {
    loading.value = false
  }
}

function freshForm() {
  const result = {}
  for (const field of activeTable.value.fields) {
    if (field.default !== undefined) result[field.name] = field.default
    else if (field.type === 'boolean') result[field.name] = false
    else result[field.name] = ''
  }
  return result
}

function openCreate() {
  editingId.value = null
  formValues.value = freshForm()
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  const result = freshForm()
  for (const field of activeTable.value.fields) {
    const value = row[field.name]
    if (field.type === 'json') {
      if (value == null) result[field.name] = ''
      else if (typeof value === 'string') {
        try { result[field.name] = JSON.stringify(JSON.parse(value), null, 2) }
        catch { result[field.name] = JSON.stringify(value, null, 2) }
      } else result[field.name] = JSON.stringify(value, null, 2)
    }
    else if (field.type === 'boolean') result[field.name] = value === true || value === 1 || value === '1'
    else if (field.type === 'datetime') result[field.name] = value == null ? '' : String(value).replace(' ', 'T').slice(0, 16)
    else result[field.name] = value == null ? '' : value
  }
  formValues.value = result
  errorMessage.value = ''
  dialogOpen.value = true
}

function closeDialog() {
  dialogOpen.value = false
  editingId.value = null
}

function buildPayload() {
  const payload = {}
  for (const field of activeTable.value.fields) {
    const value = formValues.value[field.name]
    if (value === '' || value === undefined) {
      payload[field.name] = null
      continue
    }
    if (field.type === 'json') {
      try { payload[field.name] = typeof value === 'string' ? JSON.parse(value) : value }
      catch { throw new Error(`${field.label} 不是有效的 JSON。`) }
    } else if (field.type === 'number') {
      const number = Number(value)
      if (!Number.isFinite(number)) throw new Error(`${field.label} 需要填写数字。`)
      payload[field.name] = number
    } else if (field.type === 'boolean') {
      payload[field.name] = value ? 1 : 0
    } else if (field.type === 'datetime') {
      payload[field.name] = String(value).replace('T', ' ') + (String(value).length === 16 ? ':00' : '')
    } else {
      payload[field.name] = value
    }
  }
  return payload
}

async function saveRecord() {
  saving.value = true
  errorMessage.value = ''
  const wasEditing = editingId.value != null
  try {
    const payload = buildPayload()
    if (editingId.value == null) await createRecord(activeTableName.value, payload)
    else await updateRecord(activeTableName.value, editingId.value, payload)
    closeDialog()
    await loadRows()
    successMessage.value = wasEditing ? '记录已更新。' : '记录已新增。'
  } catch (error) {
    errorMessage.value = error.message || '保存失败。'
  } finally {
    saving.value = false
  }
}

async function removeRecord(row) {
  if (!window.confirm(`确定删除 ${activeTable.value.label} #${row.id} 吗？`)) return
  errorMessage.value = ''
  successMessage.value = ''
  try {
    await deleteRecord(activeTableName.value, row.id)
    await loadRows()
    successMessage.value = `已删除记录 #${row.id}。`
  } catch (error) {
    errorMessage.value = error.message || '删除失败。'
  }
}

function formatCell(value) {
  if (value == null) return '—'
  if (typeof value === 'object') return JSON.stringify(value)
  if (typeof value === 'boolean') return value ? '是' : '否'
  return String(value)
}

loadRows()
</script>

<template>
  <section class="records-page">
    <header class="records-heading">
      <div>
        <span class="eyebrow">LOCAL CRUD WORKSPACE</span>
        <h1>执行数据管理</h1>
        <p>按表查看和维护计划、定位、现场核验、成果与架次记录。</p>
      </div>
      <button class="records-refresh" type="button" :disabled="loading" @click="loadRows">{{ loading ? '读取中…' : '↻ 刷新数据' }}</button>
    </header>

    <div class="records-summary surface-card">
      <div class="summary-mark">▦</div>
      <div class="summary-copy"><strong>{{ activeTable.label }}</strong><span>{{ activeTable.hint }}</span></div>
      <div class="summary-count"><strong>{{ rows.length }}</strong><span>条记录</span></div>
      <div class="summary-count"><strong>09</strong><span>执行数据表</span></div>
    </div>

    <div class="records-tabs" aria-label="执行数据表">
      <button v-for="table in tables" :key="table.name" type="button" class="records-tab" :class="{ selected: activeTableName === table.name }" @click="activeTableName = table.name">
        <span>{{ table.label }}</span><small>{{ table.name }}</small>
      </button>
    </div>

    <section class="records-card surface-card">
      <div class="records-toolbar">
        <div class="records-table-title"><h2>{{ activeTable.label }}</h2><span>{{ activeTable.name }}</span></div>
        <div class="records-actions">
          <label class="records-search"><span>⌕</span><input v-model="searchText" type="search" placeholder="搜索当前表记录" /></label>
          <button class="primary-button" type="button" @click="openCreate">＋ 新增记录</button>
        </div>
      </div>

      <div v-if="errorMessage && !dialogOpen" class="records-alert error-alert">{{ errorMessage }}</div>
      <div v-else-if="successMessage" class="records-alert success-alert">{{ successMessage }}</div>

      <div class="records-table-wrap">
        <table class="records-table">
          <thead><tr><th v-for="column in columns" :key="column">{{ column }}</th><th class="operation-head">操作</th></tr></thead>
          <tbody>
            <tr v-for="row in pageRows" :key="row.id">
              <td v-for="column in columns" :key="column" :title="formatCell(row[column])">{{ formatCell(row[column]) }}</td>
              <td class="row-actions"><button type="button" @click="openEdit(row)">编辑</button><button type="button" class="delete-action" @click="removeRecord(row)">删除</button></td>
            </tr>
            <tr v-if="!loading && pageRows.length === 0"><td class="empty-cell" :colspan="columns.length + 1">{{ searchText ? '没有匹配的记录。' : '当前表暂无记录，可以新增一条。' }}</td></tr>
            <tr v-if="loading"><td class="empty-cell" :colspan="columns.length + 1">正在读取数据库记录…</td></tr>
          </tbody>
        </table>
      </div>

      <footer class="records-pagination"><span>{{ visibleRange }} · 共 {{ filteredRows.length }} 条</span><div><button type="button" :disabled="page <= 1" @click="page--">上一页</button><span>第 {{ page }} / {{ pageCount }} 页</span><button type="button" :disabled="page >= pageCount" @click="page++">下一页</button></div></footer>
      <p class="records-footnote">新增记录时请填写数据库中已存在的关联 ID。此页面是基础 CRUD 工具，不执行计划发布、定位核验或成果验收流程。</p>
    </section>

    <div v-if="dialogOpen" class="dialog-backdrop" @click.self="closeDialog">
      <section class="record-dialog" role="dialog" aria-modal="true" :aria-label="editingId == null ? '新增记录' : '编辑记录'">
        <header class="dialog-heading"><div><span class="eyebrow">{{ activeTable.name }}</span><h2>{{ editingId == null ? '新增' : `编辑 #${editingId}` }} · {{ activeTable.label }}</h2></div><button type="button" class="dialog-close" aria-label="关闭" @click="closeDialog">×</button></header>
        <div v-if="errorMessage" class="records-alert error-alert">{{ errorMessage }}</div>
        <form class="record-form" @submit.prevent="saveRecord">
          <label v-for="field in activeTable.fields" :key="field.name" class="record-field" :class="{ wide: field.type === 'json' || field.type === 'text' }">
            <span>{{ field.label }} <i v-if="field.required">必填</i><small>{{ field.name }}</small></span>
            <textarea v-if="field.type === 'json'" v-model="formValues[field.name]" :required="field.required" rows="5" spellcheck="false" :placeholder="'{ }'" />
            <textarea v-else-if="field.type === 'text' && ['summary', 'reason', 'opinion', 'instructions', 'description', 'exception_note', 'correction_reason', 'review_note'].includes(field.name)" v-model="formValues[field.name]" :required="field.required" rows="3" />
            <input v-else-if="field.type === 'number'" v-model="formValues[field.name]" :required="field.required" type="number" step="any" />
            <input v-else-if="field.type === 'datetime'" v-model="formValues[field.name]" :required="field.required" type="datetime-local" />
            <label v-else-if="field.type === 'boolean'" class="boolean-field"><input v-model="formValues[field.name]" type="checkbox" /><span>{{ formValues[field.name] ? '是' : '否' }}</span></label>
            <input v-else v-model="formValues[field.name]" :required="field.required" type="text" />
          </label>
          <div class="dialog-actions"><button class="secondary-button" type="button" @click="closeDialog">取消</button><button class="primary-button" type="submit" :disabled="saving">{{ saving ? '保存中…' : '保存记录' }}</button></div>
        </form>
      </section>
    </div>
  </section>
</template>

<style scoped>
.records-page{display:grid;gap:20px}.records-heading{display:flex;justify-content:space-between;align-items:flex-end;gap:20px}.records-heading h1{margin:7px 0 6px}.records-heading p{margin:0;color:#7b8a80;font-size:13px}.records-refresh,.secondary-button{padding:10px 14px;border:1px solid #dce6dc;border-radius:9px;background:#fff;color:#365b43;font-size:12px;font-weight:600}.records-summary{display:flex;align-items:center;gap:13px;padding:18px 20px}.summary-mark{display:grid;place-items:center;width:44px;height:44px;border-radius:12px;background:#e9f3eb;color:#33714b;font-size:22px}.summary-copy{display:grid;gap:3px;flex:1}.summary-copy strong{font-size:14px}.summary-copy span,.summary-count span{color:#86938a;font-size:11px}.summary-count{display:grid;min-width:90px;gap:2px;padding-left:19px;border-left:1px solid #edf0ec}.summary-count strong{font-size:17px;color:#285a3c}.records-tabs{display:grid;grid-template-columns:repeat(5,minmax(0,1fr));gap:9px}.records-tab{min-width:0;padding:11px 12px;border:1px solid #e3e9e2;border-radius:10px;background:#fff;color:#40594a;text-align:left;transition:.15s}.records-tab:hover{border-color:#a9c8b0}.records-tab.selected{border-color:#5c9b70;background:#edf5ee;box-shadow:inset 0 0 0 1px #5c9b7026;color:#245a3a}.records-tab span,.records-tab small{display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.records-tab span{font-size:12px;font-weight:650}.records-tab small{margin-top:3px;color:#91a097;font-size:9px}.records-card{overflow:hidden}.records-toolbar{display:flex;justify-content:space-between;align-items:center;gap:18px;padding:20px 22px;border-bottom:1px solid #edf0ec}.records-table-title h2{margin:0;font-size:17px}.records-table-title span{display:block;margin-top:3px;color:#98a39b;font-size:10px}.records-actions{display:flex;align-items:center;gap:10px}.records-search{display:flex;align-items:center;gap:7px;width:220px;padding:8px 10px;border:1px solid #e0e6df;border-radius:8px;color:#91a097}.records-search input{width:100%;border:0;outline:0;color:#26392d;font-size:11px}.records-search span{font-size:19px}.records-alert{margin:14px 20px;padding:10px 12px;border-radius:8px;font-size:12px}.error-alert{background:#fff1ee;color:#a2473d}.success-alert{background:#edf6ef;color:#35714a}.records-table-wrap{overflow:auto}.records-table{width:100%;border-collapse:collapse;text-align:left}.records-table th{padding:11px 14px;background:#f5f8f4;color:#79877e;font-size:10px;font-weight:700;white-space:nowrap}.records-table td{max-width:260px;padding:12px 14px;border-top:1px solid #edf0ec;color:#394e40;font-size:11px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.records-table tbody tr:hover{background:#fafcf9}.operation-head{text-align:right}.row-actions{text-align:right;white-space:nowrap}.row-actions button{padding:4px 8px;background:transparent;color:#33724b;font-size:11px}.row-actions .delete-action{color:#aa5048}.empty-cell{height:110px;text-align:center;color:#98a49b!important}.records-pagination{display:flex;justify-content:space-between;align-items:center;padding:14px 19px;border-top:1px solid #edf0ec;color:#849188;font-size:10px}.records-pagination div{display:flex;align-items:center;gap:12px}.records-pagination button{padding:6px 9px;border:1px solid #e2e8e1;border-radius:7px;background:#fff;color:#486450;font-size:10px}.records-pagination button:disabled{opacity:.45}.records-footnote{margin:0;padding:0 20px 17px;color:#9aa59d;font-size:10px}.dialog-backdrop{position:fixed;inset:0;z-index:60;display:grid;place-items:center;padding:22px;background:#12271dcc;backdrop-filter:blur(3px)}.record-dialog{width:min(760px,100%);max-height:min(90vh,900px);overflow:auto;border:1px solid #e5ebe4;border-radius:16px;background:#fff;box-shadow:0 24px 80px #0b211477}.dialog-heading{position:sticky;top:0;z-index:2;display:flex;justify-content:space-between;align-items:flex-start;padding:20px 23px;border-bottom:1px solid #edf0ec;background:#fff}.dialog-heading h2{margin:5px 0 0;font-size:17px}.dialog-close{width:30px;height:30px;border-radius:8px;background:#f1f5f1;color:#617266;font-size:22px;line-height:1}.record-form{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px;padding:20px 23px}.record-field{display:grid;gap:6px;min-width:0;color:#54675a;font-size:11px}.record-field.wide{grid-column:1/-1}.record-field>span{display:flex;align-items:center;gap:7px}.record-field>span i{color:#b05249;font-size:9px;font-style:normal}.record-field>span small{margin-left:auto;color:#a0aaa3;font-size:9px}.record-field input:not([type=checkbox]),.record-field textarea{width:100%;padding:9px 10px;border:1px solid #dde5dd;border-radius:8px;background:#fff;color:#26392d;font-size:11px;outline:none}.record-field input:focus,.record-field textarea:focus{border-color:#76a985;box-shadow:0 0 0 3px #4e9c691b}.record-field textarea{resize:vertical;font-family:ui-monospace,Consolas,monospace}.boolean-field{display:flex;align-items:center;gap:8px;height:38px;padding:0 10px;border:1px solid #dde5dd;border-radius:8px;color:#385943}.boolean-field input{accent-color:#34774c}.dialog-actions{position:sticky;bottom:0;grid-column:1/-1;display:flex;justify-content:flex-end;gap:9px;padding-top:13px;background:#fff}.secondary-button{font-weight:500}.dialog-actions .primary-button{padding:10px 18px}
@media(max-width:980px){.records-tabs{grid-template-columns:repeat(3,minmax(0,1fr))}.records-toolbar{align-items:flex-start;flex-direction:column}.records-actions{width:100%}.records-search{flex:1}}
@media(max-width:640px){.records-heading{align-items:flex-start;flex-direction:column}.records-heading h1{font-size:25px}.records-summary{flex-wrap:wrap}.summary-count{min-width:74px;padding-left:12px}.records-tabs{grid-template-columns:repeat(2,minmax(0,1fr))}.records-actions{align-items:stretch;flex-direction:column}.records-search{width:100%}.records-toolbar{padding:17px}.records-pagination{align-items:flex-start;flex-direction:column;gap:10px}.record-form{grid-template-columns:1fr;padding:17px}.record-field.wide{grid-column:auto}.dialog-heading{padding:17px}.dialog-actions{grid-column:auto}}
</style>
