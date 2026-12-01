<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { batchDeleteSamples, deleteSample, listSamples } from '../../api/recognition/samples.js'

const rows = ref([])
const total = ref(0)
const selectedIds = ref([])
const loading = ref(false)
const error = ref('')
const filters = reactive({
  speciesId: '',
  mediaType: '',
  reviewStatus: '',
  unidentifiedOnly: false,
  page: 1,
  pageSize: 20
})

const allSelected = computed(() => rows.value.length > 0 && rows.value.every(item => selectedIds.value.includes(item.sampleId)))

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await listSamples(filters)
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
  selectedIds.value = allSelected.value ? [] : rows.value.map(item => item.sampleId)
}

function toggle(id) {
  selectedIds.value = selectedIds.value.includes(id)
    ? selectedIds.value.filter(item => item !== id)
    : [...selectedIds.value, id]
}

async function removeBatch() {
  if (!selectedIds.value.length || !window.confirm(`确认删除已选的 ${selectedIds.value.length} 个样本？`)) return
  try {
    const result = await batchDeleteSamples(selectedIds.value)
    if (result.failures.length) {
      window.alert(`成功 ${result.successCount} 个，失败 ${result.failures.length} 个：${result.failures.map(x => x.message).join('；')}`)
    }
    await load()
  } catch (cause) {
    error.value = cause.message
  }
}

async function removeOne(row) {
  if (!window.confirm(`确认删除样本 ${row.sampleId}？`)) return
  try {
    await deleteSample(row.sampleId)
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
      <h1>样本管理</h1>
      <p class="muted">详情展示图片或试听音频；一份媒体内容只对应一个样本。</p>
    </div>
    <RouterLink class="entry-card" to="/recognition/samples/new"><strong>上传并新建</strong><span>支持图片和音频</span></RouterLink>
  </div>

  <form class="toolbar" @submit.prevent="search">
    <label>物种 ID <input v-model="filters.speciesId" inputmode="numeric" placeholder="可空"></label>
    <label>媒体
      <select v-model="filters.mediaType">
        <option value="">全部</option>
        <option value="IMAGE">图片</option>
        <option value="AUDIO">音频</option>
      </select>
    </label>
    <label>审核
      <select v-model="filters.reviewStatus">
        <option value="">全部</option>
        <option value="PENDING">待审核</option>
        <option value="APPROVED">已通过</option>
        <option value="RETURNED">已退回</option>
      </select>
    </label>
    <label><input v-model="filters.unidentifiedOnly" type="checkbox"> 只看待鉴定</label>
    <button :disabled="loading" type="submit">{{ loading ? '查询中…' : '查询' }}</button>
  </form>

  <p v-if="error" class="error">{{ error }}</p>
  <div class="actions">
    <span>共计 {{ total }} 条，已选 {{ selectedIds.length }} 条</span>
    <button class="danger" :disabled="!selectedIds.length" @click="removeBatch">批量删除</button>
  </div>

  <div v-if="!loading && !rows.length" class="empty">没有符合条件的样本</div>
  <div v-else class="table-wrap">
    <table>
      <thead>
        <tr>
          <th><input :checked="allSelected" type="checkbox" aria-label="全选本页" @change="toggleAll"></th>
          <th>样本</th><th>媒体</th><th>物种</th><th>审核</th><th>可见范围</th><th>采集时间</th><th>操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.sampleId">
          <td><input :checked="selectedIds.includes(row.sampleId)" type="checkbox" :aria-label="`选择样本 ${row.sampleId}`" @change="toggle(row.sampleId)"></td>
          <td><RouterLink :to="`/recognition/samples/${row.sampleId}`">{{ row.sampleId }}</RouterLink></td>
          <td><span class="tag">{{ row.mediaType === 'IMAGE' ? '图片' : '音频' }}</span></td>
          <td>{{ row.speciesId || '待鉴定' }}</td>
          <td><span class="status">{{ row.reviewStatus }}</span></td>
          <td>{{ row.visibility }}</td>
          <td>{{ row.collectedAt || '未填写' }}</td>
          <td class="actions">
            <RouterLink :to="`/recognition/samples/${row.sampleId}/edit`">编辑</RouterLink>
            <button class="danger" @click="removeOne(row)">删除</button>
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
