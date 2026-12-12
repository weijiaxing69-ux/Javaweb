<script setup>
import { computed, inject, onMounted, reactive, ref } from 'vue'
import { knowledge, batchDelete } from '../../api/knowledge/index.js'
import { articleStatusLabels, dateText } from './utils.js'

// 科普文章列表：普通用户默认只看已发布文章；作者勾选“只看我的”后可查看自己的全部状态。
const session = inject('knowledgeSession')
const rows = ref([])
const total = ref(0)
const loading = ref(true)
const error = ref('')
const filters = reactive({ keyword: '', mine: false, status: 'PUBLISHED', page: 1, pageSize: 20 })
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / filters.pageSize)))

// 统一列表规范：本页复选、全选、批量删除；切页/筛选后清空选择。
const selected = ref([])
const notice = ref('')
const allSelected = computed(() => rows.value.length > 0 && selected.value.length === rows.value.length)
function toggleSelect(id) {
  const index = selected.value.indexOf(id)
  if (index >= 0) selected.value.splice(index, 1)
  else selected.value.push(id)
}
function toggleAll() {
  selected.value = allSelected.value ? [] : rows.value.map(row => row.id)
}
async function removeSelected() {
  if (!selected.value.length) return
  if (!confirm(`确认删除选中的 ${selected.value.length} 篇文章？`)) return
  error.value = ''
  notice.value = ''
  try {
    const result = await batchDelete('articles', selected.value)
    const failed = result.failures?.length ?? 0
    notice.value = `成功删除 ${result.successCount} 条${failed ? `，失败 ${failed} 条` : ''}`
    selected.value = []
    await load()
  } catch (ex) {
    error.value = ex.message
  }
}
// 只有作者本人或管理员可以按状态筛选；普通浏览者看不到草稿/待审文章。
const canFilterStatus = computed(() => filters.mine || session.value?.admin)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({ page: filters.page, pageSize: filters.pageSize })
    if (filters.keyword) params.set('keyword', filters.keyword)
    if (filters.mine) params.set('mine', 'true')
    if (canFilterStatus.value && filters.status) params.set('status', filters.status)
    const result = await knowledge(`/articles?${params}`)
    rows.value = result.items
    total.value = result.total
    filters.page = result.page
    selected.value = []
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

function search() {
  filters.page = 1
  load()
}

// 切换“只看我的”时同步状态筛选：自己的文章显示全部状态，公开列表只看已发布。
function toggleMine() {
  filters.status = filters.mine ? '' : 'PUBLISHED'
  search()
}

// 作者本人或管理员可以编辑；其他用户只能阅读。
function canEdit(row) {
  return Boolean(session.value && (session.value.admin || row.authorId === session.value.id))
}

function page(delta) {
  filters.page += delta
  load()
}

onMounted(load)
</script>

<template>
  <div class="kn-panel">
    <div class="panel-heading">
      <div>
        <h2>科普文章</h2>
        <p class="hint">注册用户可以撰写科普文章；提交审核并发布后对所有用户公开。</p>
      </div>
      <RouterLink class="button" to="/knowledge/articles/new">写科普文章</RouterLink>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <form class="toolbar" @submit.prevent="search">
      <input v-model="filters.keyword" aria-label="文章关键词" placeholder="标题或正文关键词" />
      <label class="inline"><input v-model="filters.mine" type="checkbox" @change="toggleMine" />只看我的文章</label>
      <select v-if="canFilterStatus" v-model="filters.status" aria-label="文章状态" @change="search">
        <option value="">全部（含未发布）</option>
        <option v-for="(label, value) of articleStatusLabels" :key="value" :value="value">{{ label }}</option>
      </select>
      <button>查询</button>
    </form>

    <p v-if="loading" role="status">正在读取科普文章…</p>
    <div v-else class="table-wrap">
      <div class="list-toolbar">
        <label class="filter-check"><input type="checkbox" :checked="allSelected" @change="toggleAll" /> 全选本页</label>
        <button type="button" class="link-btn danger" :disabled="!selected.length" @click="removeSelected">
          批量删除（{{ selected.length }}）
        </button>
      </div>
      <table>
        <thead><tr><th class="check-cell"><input type="checkbox" :checked="allSelected" aria-label="全选本页" @change="toggleAll" /></th><th>标题</th><th>状态</th><th>作者编号</th><th>更新时间</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id">
            <td class="check-cell"><input type="checkbox" :checked="selected.includes(row.id)" :aria-label="'选择' + row.title" @change="toggleSelect(row.id)" /></td>
            <td><RouterLink :to="`/knowledge/articles/${row.id}`">{{ row.title }}</RouterLink></td>
            <td><span class="badge" :class="'status-' + String(row.status).toLowerCase()">{{ articleStatusLabels[row.status] || row.status }}</span></td>
            <td>{{ row.authorId }}</td>
            <td>{{ dateText(row.updatedAt) }}</td>
            <td class="row-actions">
              <RouterLink :to="`/knowledge/articles/${row.id}`">阅读</RouterLink>
              <RouterLink v-if="canEdit(row)" :to="`/knowledge/articles/${row.id}/edit`">编辑</RouterLink>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="6" class="empty">暂无符合条件的文章</td></tr>
        </tbody>
      </table>
    </div>

    <div class="pagination">
      <span>共 {{ total }} 条 · 第 {{ filters.page }} / {{ totalPages }} 页</span>
      <button class="secondary" :disabled="filters.page <= 1" @click="page(-1)">上一页</button>
      <button class="secondary" :disabled="filters.page >= totalPages" @click="page(1)">下一页</button>
    </div>
  </div>
</template>
