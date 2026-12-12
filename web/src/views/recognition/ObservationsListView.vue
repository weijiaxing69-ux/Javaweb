<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { batchDeleteObservations, deleteObservation, listObservations } from '../../api/recognition/observations.js'
import { knowledge } from '../../api/knowledge/index.js'

const STATUS = { DRAFT: '草稿', SUBMITTED: '已提交', RETURNED: '已退回', APPROVED: '已通过' }
const STATUS_TAG = {
  DRAFT: 'tag tag-plain',
  SUBMITTED: 'tag tag-warn',
  RETURNED: 'tag tag-off',
  APPROVED: 'tag'
}
const VISIBILITY = { PRIVATE: '仅自己', ORG: '同单位', PUBLIC: '公开' }

const rows = ref([])
const total = ref(0)
const selectedIds = ref([])
const loading = ref(false)
const error = ref('')
const speciesOptions = ref([])
const filters = reactive({
  status: '',
  speciesId: '',
  observedFrom: '',
  observedTo: '',
  organizationOnly: false,
  page: 1,
  pageSize: 20
})

const allSelected = computed(() => rows.value.length > 0 && rows.value.every(item => selectedIds.value.includes(item.observationId)))
const pages = computed(() => Math.max(1, Math.ceil(total.value / filters.pageSize)))

/** 物种列优先显示已鉴定物种名，其次暂定名称，最后“待鉴定”。 */
function speciesLabel(row) {
  return row.speciesName || row.provisionalName || '待鉴定'
}

function when(value) {
  return value ? value.slice(0, 16).replace('T', ' ') : '—'
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await listObservations(filters)
    rows.value = data.items
    total.value = data.total
    filters.page = data.page
    filters.pageSize = data.pageSize
    selectedIds.value = []
  } catch (cause) {
    error.value = cause.message
  } finally {
    loading.value = false
  }
}

async function loadSpeciesOptions() {
  try {
    speciesOptions.value = await knowledge('/species/options')
  } catch {
    speciesOptions.value = []
  }
}

function search() {
  filters.page = 1
  load()
}

function toggleAll() {
  selectedIds.value = allSelected.value ? [] : rows.value.map(item => item.observationId)
}

function toggle(id) {
  selectedIds.value = selectedIds.value.includes(id)
    ? selectedIds.value.filter(item => item !== id)
    : [...selectedIds.value, id]
}

async function removeBatch() {
  if (!selectedIds.value.length || !window.confirm(`确认删除已选的 ${selectedIds.value.length} 条观察？`)) return
  try {
    const result = await batchDeleteObservations(selectedIds.value)
    if (result.failures.length) {
      window.alert(`成功 ${result.successCount} 条，失败 ${result.failures.length} 条：${result.failures.map(x => x.message).join('；')}`)
    }
    await load()
  } catch (cause) {
    error.value = cause.message
  }
}

async function removeOne(row) {
  if (!window.confirm(`确认删除观察 #${row.observationId}？`)) return
  try {
    await deleteObservation(row.observationId)
    await load()
  } catch (cause) {
    error.value = cause.message
  }
}

function changePage(offset) {
  const next = filters.page + offset
  if (next < 1 || next > pages.value) return
  filters.page = next
  load()
}

onMounted(() => {
  load()
  loadSpeciesOptions()
})
</script>

<template>
  <div class="wb-page">
    <BackLink to="/zhitu" label="返回知图" />

    <header class="wb-page-head">
      <div>
        <p class="eyebrow">OBSERVATIONS</p>
        <h1>观察记录</h1>
        <p class="wb-page-desc">记录一次野外观察的物种、时间、生境和位置；草稿可以继续编辑，提交后等待审核。</p>
      </div>
      <RouterLink class="wb-btn" to="/recognition/observations/new">新建观察</RouterLink>
    </header>

    <form class="filter-bar" @submit.prevent="search">
      <select v-model="filters.status" aria-label="状态">
        <option value="">全部状态</option>
        <option v-for="(label, code) in STATUS" :key="code" :value="code">{{ label }}</option>
      </select>
      <select v-model="filters.speciesId" aria-label="物种">
        <option value="">全部物种</option>
        <option v-for="species in speciesOptions" :key="species.id" :value="species.id">{{ species.nameZh }}</option>
      </select>
      <label class="date-field">从 <input v-model="filters.observedFrom" type="date"></label>
      <label class="date-field">到 <input v-model="filters.observedTo" type="date"></label>
      <label class="check-inline"><input v-model="filters.organizationOnly" type="checkbox"> 只看同单位</label>
      <button :disabled="loading" type="submit">{{ loading ? '查询中…' : '查询' }}</button>
      <span class="filter-total">共 {{ total }} 条观察</span>
    </form>

    <p v-if="error" class="error" role="alert">{{ error }}</p>

    <section class="panel">
      <div class="panel-head">
        <h2>观察列表</h2>
        <div class="row-actions">
          <span class="muted">已选 {{ selectedIds.length }} 条</span>
          <button class="link-btn danger" :disabled="!selectedIds.length" @click="removeBatch">批量删除</button>
        </div>
      </div>

      <p v-if="loading" class="wb-loading">正在读取观察记录…</p>
      <table v-else class="wb-table">
        <thead>
          <tr>
            <th><input :checked="allSelected" type="checkbox" aria-label="全选本页" @change="toggleAll"></th>
            <th>编号</th>
            <th>物种</th>
            <th>观察时间</th>
            <th>生境</th>
            <th>可见范围</th>
            <th>状态</th>
            <th>关联样本</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in rows" :key="row.observationId">
            <td><input :checked="selectedIds.includes(row.observationId)" type="checkbox" :aria-label="`选择观察 ${row.observationId}`" @change="toggle(row.observationId)"></td>
            <td><RouterLink :to="`/recognition/observations/${row.observationId}`">#{{ row.observationId }}</RouterLink></td>
            <td>{{ speciesLabel(row) }}</td>
            <td class="muted">{{ when(row.observedAt) }}</td>
            <td>{{ row.habitat }}</td>
            <td>{{ VISIBILITY[row.visibility] ?? row.visibility }}</td>
            <td><span :class="STATUS_TAG[row.status] ?? 'tag'">{{ STATUS[row.status] ?? row.status }}</span></td>
            <td>{{ row.sampleIds.length }} 个</td>
            <td class="row-links">
              <RouterLink :to="`/recognition/observations/${row.observationId}`">{{ ['DRAFT', 'RETURNED'].includes(row.status) ? '编辑' : '查看' }}</RouterLink>
              <button v-if="['DRAFT', 'RETURNED'].includes(row.status)" class="link-btn danger" @click="removeOne(row)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="9" class="panel-empty">还没有观察记录</td></tr>
        </tbody>
      </table>

      <div class="pager">
        <span>第 {{ filters.page }} / {{ pages }} 页</span>
        <button type="button" :disabled="filters.page <= 1 || loading" @click="changePage(-1)">上一页</button>
        <button type="button" :disabled="filters.page >= pages || loading" @click="changePage(1)">下一页</button>
      </div>
    </section>
  </div>
</template>
