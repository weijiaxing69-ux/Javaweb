<script setup>
import { computed, inject, onMounted, reactive, ref } from 'vue'
import { knowledge, write } from '../../api/knowledge/index.js'
import { entityTypeLabels, reviewLabels } from './utils.js'

// 知识关系页：专家/管理员维护 subject -> predicate -> object，普通用户只读已通过关系。
const canReview = inject('knowledgeCanReview')
const rows = ref([])
const total = ref(0)
const entities = ref([])
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')
const form = reactive({ subjectId: '', predicate: '', objectId: '', source: '', reviewStatus: 'PENDING' })
const filters = reactive({ page: 1, pageSize: 20, reviewStatus: 'APPROVED' })
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / filters.pageSize)))

// 关系两端都必须是知识节点；一次取 100 个作为下拉选项，演示数据量足够。
async function loadEntities() {
  try {
    const result = await knowledge('/entities?pageSize=100')
    entities.value = result.items
  } catch {
    entities.value = []
  }
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({ page: filters.page, pageSize: filters.pageSize })
    if (filters.reviewStatus) params.set('reviewStatus', filters.reviewStatus)
    const result = await knowledge(`/relations?${params}`)
    rows.value = result.items
    total.value = result.total
    filters.page = result.page
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// 节点标签同时显示名称和类型，避免同名节点难以区分。
function entityLabel(entity) {
  return `${entity.name}（${entityTypeLabels[entity.entityType] || entity.entityType}）`
}

// 新建关系：前端先拦住“主体=客体”，后端还会校验重复关系、节点存在性和审核权限。
async function create() {
  saving.value = true
  error.value = ''
  notice.value = ''
  try {
    if (form.subjectId === form.objectId) throw new Error('主体和客体不能相同')
    await write('/relations', 'POST', {
      subjectId: form.subjectId,
      predicate: form.predicate,
      objectId: form.objectId,
      source: form.source,
      reviewStatus: form.reviewStatus
    })
    notice.value = '知识关系已创建'
    Object.assign(form, { subjectId: '', predicate: '', objectId: '', source: '', reviewStatus: 'PENDING' })
    await load()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 审核关系：PATCH 只提交 reviewStatus，后端校验专家/管理员身份。
async function setStatus(row, reviewStatus) {
  if (!confirm(`确认将该关系标记为“${reviewLabels[reviewStatus]}”？`)) return
  saving.value = true
  error.value = ''
  try {
    await write(`/relations/${row.id}`, 'PATCH', { reviewStatus })
    notice.value = '审核状态已更新'
    await load()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  if (!confirm(`确认删除关系“${row.subjectName} —${row.predicate}→ ${row.objectName}”？`)) return
  saving.value = true
  error.value = ''
  try {
    await write(`/relations/${row.id}`, 'DELETE')
    notice.value = '知识关系已删除'
    await load()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

function search() {
  filters.page = 1
  load()
}

function page(delta) {
  filters.page += delta
  load()
}

onMounted(() => {
  loadEntities()
  load()
})
</script>

<template>
  <div class="kn-panel">
    <div class="panel-heading">
      <div>
        <h2>知识关系</h2>
        <p class="hint">关系用于连接物种、观察、文章、生境和食物等知识节点。普通用户只能看到已通过的关系。</p>
      </div>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <form class="toolbar" @submit.prevent="search">
      <select v-if="canReview" v-model="filters.reviewStatus" aria-label="关系审核状态" @change="search">
        <option value="">全部（含待审）</option>
        <option value="PENDING">待审核</option>
        <option value="APPROVED">已通过</option>
        <option value="RETURNED">已退回</option>
      </select>
      <button>刷新</button>
    </form>

    <p v-if="loading" role="status">正在读取知识关系…</p>
    <div v-else class="table-wrap">
      <table>
        <thead><tr><th>主体</th><th>关系</th><th>客体</th><th>状态</th><th>来源</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id">
            <td>{{ row.subjectName || '未公开节点' }}</td>
            <td>{{ row.predicate }}</td>
            <td>{{ row.objectName || '未公开节点' }}</td>
            <td><span class="badge" :class="'status-' + String(row.reviewStatus).toLowerCase()">{{ reviewLabels[row.reviewStatus] || row.reviewStatus }}</span></td>
            <td class="source-cell">{{ row.source }}</td>
            <td class="row-actions">
              <template v-if="canReview">
                <button v-if="row.reviewStatus !== 'APPROVED'" class="link-button" :disabled="saving" @click="setStatus(row, 'APPROVED')">通过</button>
                <button v-if="row.reviewStatus !== 'RETURNED'" class="link-button" :disabled="saving" @click="setStatus(row, 'RETURNED')">退回</button>
                <button class="link-danger" :disabled="saving" @click="remove(row)">删除</button>
              </template>
              <span v-else class="muted">只读</span>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="6" class="empty">暂无知识关系</td></tr>
        </tbody>
      </table>
    </div>

    <div class="pagination">
      <span>共 {{ total }} 条 · 第 {{ filters.page }} / {{ totalPages }} 页</span>
      <button class="secondary" :disabled="filters.page <= 1" @click="page(-1)">上一页</button>
      <button class="secondary" :disabled="filters.page >= totalPages" @click="page(1)">下一页</button>
    </div>

    <form v-if="canReview" class="resource-form" @submit.prevent="create">
      <h3>新建知识关系</h3>
      <p class="wide hint">如果节点不存在，请先在“知识节点”中创建生境、食物等节点；物种、文章节点会随档案自动生成。</p>
      <label>主体节点
        <select v-model="form.subjectId" required>
          <option value="">请选择</option>
          <option v-for="entity in entities" :key="entity.id" :value="entity.id">{{ entityLabel(entity) }}</option>
        </select>
      </label>
      <label>客体节点
        <select v-model="form.objectId" required>
          <option value="">请选择</option>
          <option v-for="entity in entities" :key="entity.id" :value="entity.id">{{ entityLabel(entity) }}</option>
        </select>
      </label>
      <label>关系类型<input v-model="form.predicate" required maxlength="64" placeholder="例如：栖息于、以……为食、见于文章" /></label>
      <label>审核状态
        <select v-model="form.reviewStatus">
          <option value="PENDING">待审核</option>
          <option value="APPROVED">已通过</option>
          <option value="RETURNED">已退回</option>
        </select>
      </label>
      <label class="wide">关系来源<textarea v-model="form.source" required rows="3" maxlength="20000" /></label>
      <div class="toolbar wide"><button :disabled="saving">{{ saving ? '保存中…' : '创建关系' }}</button></div>
    </form>
  </div>
</template>
