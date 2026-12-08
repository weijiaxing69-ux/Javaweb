<script setup>
import { computed, inject, onMounted, reactive, ref } from 'vue'
import { knowledge, write } from '../../api/knowledge/index.js'
import { articleStatusLabels, entityTypeLabels } from './utils.js'

// 知识节点维护页（专家/管理员可见）：管理生境、食物等独立节点。
// 物种/文章节点由档案自动生成，页面上只显示“由档案维护”，不允许在这里改。
const canReview = inject('knowledgeCanReview')
const rows = ref([])
const total = ref(0)
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')
const editingId = ref(null)
const formOpen = ref(false)
const filters = reactive({ type: '', keyword: '', page: 1, pageSize: 20 })
const form = reactive({ entityType: 'HABITAT', name: '', description: '', source: '' })
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / filters.pageSize)))

async function load() {
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({ page: filters.page, pageSize: filters.pageSize })
    if (filters.type) params.set('type', filters.type)
    if (filters.keyword) params.set('keyword', filters.keyword)
    const result = await knowledge(`/entities?${params}`)
    rows.value = result.items
    total.value = result.total
    filters.page = result.page
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

function startCreate() {
  editingId.value = null
  Object.assign(form, { entityType: 'HABITAT', name: '', description: '', source: '' })
  formOpen.value = true
  notice.value = ''
}

// 编辑时不允许改 entityType：节点类型决定它关联什么，创建后应保持稳定。
function startEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    entityType: row.entityType,
    name: row.name,
    description: row.description || '',
    source: row.source
  })
  formOpen.value = true
  notice.value = ''
}

async function save() {
  saving.value = true
  error.value = ''
  try {
    const body = {
      name: form.name,
      description: form.description || null,
      source: form.source
    }
    if (editingId.value) {
      await write(`/entities/${editingId.value}`, 'PATCH', body)
      notice.value = '知识节点已更新'
    } else {
      // 新建时才提交 entityType；后端会校验类型与关联字段是否匹配。
      await write('/entities', 'POST', { ...body, entityType: form.entityType })
      notice.value = '知识节点已创建'
    }
    formOpen.value = false
    await load()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 被关系引用的节点不能删除，后端会返回 409，错误信息显示在页面上。
async function remove(row) {
  if (!confirm(`确认删除知识节点“${row.name}”？存在关系时会被拒绝。`)) return
  saving.value = true
  error.value = ''
  try {
    await write(`/entities/${row.id}`, 'DELETE')
    notice.value = '知识节点已删除'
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

onMounted(load)
</script>

<template>
  <div class="kn-panel">
    <div class="panel-heading">
      <div>
        <h2>知识节点</h2>
        <p class="hint">物种、文章节点随档案自动生成。这里可以补充生境、食物等独立节点，供知识关系引用。</p>
      </div>
      <button v-if="canReview" @click="startCreate">新建独立节点</button>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <form class="toolbar" @submit.prevent="search">
      <input v-model="filters.keyword" aria-label="节点关键词" placeholder="节点名称或简介" />
      <select v-model="filters.type" aria-label="节点类型" @change="search">
        <option value="">全部类型</option>
        <option v-for="(label, value) of entityTypeLabels" :key="value" :value="value">{{ label }}</option>
      </select>
      <button>查询</button>
    </form>

    <p v-if="loading" role="status">正在读取知识节点…</p>
    <div v-else class="table-wrap">
      <table>
        <thead><tr><th>名称</th><th>类型</th><th>关联对象</th><th>简介</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id">
            <td>{{ row.name }}</td>
            <td><span class="badge">{{ entityTypeLabels[row.entityType] || row.entityType }}</span></td>
            <td>
              <RouterLink v-if="row.speciesId" :to="`/knowledge/species/${row.speciesId}`">物种 {{ row.speciesId }}</RouterLink>
              <RouterLink v-else-if="row.articleId && row.articleStatus === 'PUBLISHED'" :to="`/knowledge/articles/${row.articleId}`">文章 {{ row.articleId }}</RouterLink>
              <span v-else-if="row.articleId">文章 {{ row.articleId }}（{{ articleStatusLabels[row.articleStatus] || '不可访问' }}）</span>
              <span v-else-if="row.observationId">观察 {{ row.observationId }}</span>
              <span v-else>独立节点</span>
            </td>
            <td class="source-cell">{{ row.description || '—' }}</td>
            <td class="row-actions">
              <span v-if="row.speciesId || row.articleId || row.observationId" class="muted">由档案维护</span>
              <template v-else-if="canReview">
                <button class="link-button" @click="startEdit(row)">编辑</button>
                <button class="link-danger" :disabled="saving" @click="remove(row)">删除</button>
              </template>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="5" class="empty">暂无知识节点</td></tr>
        </tbody>
      </table>
    </div>

    <div class="pagination">
      <span>共 {{ total }} 条 · 第 {{ filters.page }} / {{ totalPages }} 页</span>
      <button class="secondary" :disabled="filters.page <= 1" @click="page(-1)">上一页</button>
      <button class="secondary" :disabled="filters.page >= totalPages" @click="page(1)">下一页</button>
    </div>

    <form v-if="canReview && formOpen" class="resource-form" @submit.prevent="save">
      <h3>{{ editingId ? '编辑知识节点' : '新建独立知识节点' }}</h3>
      <label v-if="!editingId">节点类型
        <select v-model="form.entityType">
          <option value="HABITAT">生境</option>
          <option value="FOOD">食物</option>
          <option value="OTHER">其他</option>
        </select>
      </label>
      <label>节点名称<input v-model="form.name" required maxlength="180" /></label>
      <label class="wide">简介<textarea v-model="form.description" rows="3" maxlength="20000" /></label>
      <label class="wide">来源<textarea v-model="form.source" required rows="3" maxlength="20000" /></label>
      <div class="toolbar wide">
        <button :disabled="saving">{{ saving ? '保存中…' : '保存节点' }}</button>
        <button type="button" class="secondary" @click="formOpen = false">取消</button>
      </div>
    </form>
  </div>
</template>
