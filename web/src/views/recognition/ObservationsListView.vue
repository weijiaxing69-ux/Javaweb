<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { batchDeleteObservations, deleteObservation, listObservations } from '../../api/recognition/observations.js'

const rows = ref([])
const total = ref(0)
const selectedIds = ref([])
const loading = ref(false)
const error = ref('')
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
  if (!window.confirm(`确认删除观察 ${row.observationId}？`)) return
  try {
    await deleteObservation(row.observationId)
    await load()
  } catch (cause) {
    error.value = cause.message
  }
}

function changePage(offset) {
  const next = filters.page + offset
  if (next < 1 || next > Math.max(1, Math.ceil(total.value / filters.pageSize))) return
  filters.page = next
  load()
}

onMounted(load)
</script>

<template>
  <div class="actions">
    <div>
      <h1>我的观察</h1>
      <p class="muted">保存观察草稿、关联样本，并在资料完整后提交。</p>
    </div>
    <RouterLink class="entry-card" to="/recognition/observations/new"><strong>新建观察</strong><span>记录物种、时间、生境和位置</span></RouterLink>
  </div>

  <form class="toolbar" @submit.prevent="search">
    <label>状态
      <select v-model="filters.status">
        <option value="">全部</option>
        <option value="DRAFT">草稿</option>
        <option value="SUBMITTED">已提交</option>
        <option value="RETURNED">已退回</option>
        <option value="APPROVED">已通过</option>
      </select>
    </label>
    <label>物种 ID <input v-model="filters.speciesId" inputmode="numeric" placeholder="可空"></label>
    <label>开始日期 <input v-model="filters.observedFrom" type="date"></label>
    <label>结束日期 <input v-model="filters.observedTo" type="date"></label>
    <label><input v-model="filters.organizationOnly" type="checkbox"> 只看同单位</label>
    <button :disabled="loading" type="submit">{{ loading ? '查询中…' : '查询' }}</button>
  </form>

  <p v-if="error" class="error">{{ error }}</p>
  <div class="actions">
    <span>共计 {{ total }} 条，已选 {{ selectedIds.length }} 条</span>
    <button class="danger" :disabled="!selectedIds.length" @click="removeBatch">批量删除</button>
  </div>

  <div v-if="!loading && !rows.length" class="empty">还没有观察记录</div>
  <div v-else class="table-wrap">
    <table>
      <thead>
        <tr><th><input :checked="allSelected" type="checkbox" aria-label="全选本页" @change="toggleAll"></th>
          <th>观察</th><th>物种</th><th>观察时间</th><th>生境</th><th>状态</th><th>样本</th><th>操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.observationId">
          <td><input :checked="selectedIds.includes(row.observationId)" type="checkbox" :aria-label="`选择观察 ${row.observationId}`" @change="toggle(row.observationId)"></td>
          <td><RouterLink :to="`/recognition/observations/${row.observationId}`">{{ row.observationId }}</RouterLink></td>
          <td>{{ row.speciesId || row.provisionalName || '待鉴定' }}</td>
          <td>{{ row.observedAt }}</td>
          <td>{{ row.habitat }}</td>
          <td><span :class="['status', row.status.toLowerCase()]">{{ row.status }}</span></td>
          <td>{{ row.sampleIds.length }}</td>
          <td class="actions">
            <RouterLink :to="`/recognition/observations/${row.observationId}/edit`">{{ ['DRAFT', 'RETURNED'].includes(row.status) ? '编辑' : '查看' }}</RouterLink>
            <button v-if="['DRAFT', 'RETURNED'].includes(row.status)" class="danger" @click="removeOne(row)">删除</button>
          </td>
        </tr>
      </tbody>
    </table>
  </div>

  <div class="pagination">
    <button class="secondary" :disabled="filters.page <= 1 || loading" @click="changePage(-1)">上一页</button>
    <span>第 {{ filters.page }} 页，每页 {{ filters.pageSize }} 条</span>
    <button class="secondary" :disabled="filters.page * filters.pageSize >= total || loading" @click="changePage(1)">下一页</button>
  </div>
</template>
