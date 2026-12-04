<script setup>
import { ref, computed, onMounted } from 'vue'
import { listPosts, createPost, batchDelete } from '../../api/community'

const items = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const category = ref('')
const keyword = ref('')
const mineOnly = ref(false)
const loading = ref(false)
const showCreate = ref(false)
const form = ref({ category: 'NOTE', title: '', body: '' })
const selectedIds = ref([])
const allSelected = computed(() => items.value.length > 0 && selectedIds.value.length === items.value.length)

function toggleSelect(id) {
  const i = selectedIds.value.indexOf(id)
  if (i >= 0) selectedIds.value.splice(i, 1)
  else selectedIds.value.push(id)
}
function toggleAll() {
  selectedIds.value = allSelected.value ? [] : items.value.map(p => p.id)
}
async function doBatchDelete() {
  if (!selectedIds.value.length) return
  if (!confirm(`确定删除选中的 ${selectedIds.value.length} 条帖子？删除后不可恢复`)) return
  try {
    const res = await batchDelete('posts', selectedIds.value)
    alert(`删除成功 ${res.successCount} 条${res.failures && res.failures.length ? `，失败 ${res.failures.length} 条` : ''}`)
    selectedIds.value = []
    load()
  } catch (e) { alert(e.message) }
}

async function load() {
  loading.value = true
  selectedIds.value = [] // 切页/筛选后清空选择（任务书统一规范）
  try {
    const query = { page: page.value, pageSize: pageSize.value }
    if (category.value) query.category = category.value
    if (keyword.value) query.keyword = keyword.value
    if (mineOnly.value) query.mine = 'true'
    const data = await listPosts(query)
    items.value = data.items
    total.value = data.total
  } finally { loading.value = false }
}

async function submit() {
  if (!form.value.title.trim()) return alert('请填写标题')
  await createPost(form.value)
  showCreate.value = false
  form.value = { category: 'NOTE', title: '', body: '' }
  load()
}

onMounted(load)
</script>

<template>
  <div class="community">
    <div class="toolbar">
      <select v-model="category" @change="page=1;load()">
        <option value="">全部分类</option>
        <option value="NOTE">观察笔记</option>
        <option value="SCIENCE">科普分享</option>
        <option value="IDENTIFICATION">求鉴定</option>
      </select>
      <input v-model="keyword" placeholder="搜索标题" @keyup.enter="page=1;load()" />
      <label class="mine-only"><input type="checkbox" v-model="mineOnly" @change="page=1;load()" /> 只看我的</label>
      <button @click="page=1;load()">查询</button>
      <button class="primary" @click="showCreate=true">发帖</button>
    </div>
    <div v-if="items.length" class="batch-bar">
      <label><input type="checkbox" :checked="allSelected" @change="toggleAll" /> 全选</label>
      <button v-if="selectedIds.length" class="danger" @click="doBatchDelete">批量删除({{ selectedIds.length }})</button>
    </div>

    <div v-if="loading" class="empty">加载中…</div>
    <div v-else-if="items.length === 0" class="empty">暂无帖子</div>
    <div v-else class="list">
      <div v-for="p in items" :key="p.id" class="card" :class="{ selected: selectedIds.includes(p.id) }" @click="$router.push(`/community/posts/${p.id}`)">
        <div class="row">
          <input type="checkbox" :checked="selectedIds.includes(p.id)" @click.stop="toggleSelect(p.id)" />
          <div class="title">{{ p.title || '（无标题）' }}</div>
        </div>
        <div class="meta">
          <span class="tag">{{ p.category }}</span>
          <span>👍 {{ p.likeCount }}</span>
          <span>💬 {{ p.commentCount }}</span>
          <span class="status">{{ p.status }}</span>
        </div>
      </div>
    </div>
    <div class="pager">
      <span>共 {{ total }} 条</span>
      <button :disabled="page<=1" @click="page--;load()">上一页</button>
      <span>{{ page }}</span>
      <button :disabled="page*pageSize>=total" @click="page++;load()">下一页</button>
    </div>

    <div v-if="showCreate" class="modal">
      <div class="modal-box">
        <h3>发布帖子</h3>
        <select v-model="form.category">
          <option value="NOTE">观察笔记</option>
          <option value="SCIENCE">科普分享</option>
          <option value="IDENTIFICATION">求鉴定</option>
        </select>
        <input v-model="form.title" placeholder="标题" />
        <textarea v-model="form.body" placeholder="正文" rows="6"></textarea>
        <div class="actions">
          <button @click="showCreate=false">取消</button>
          <button class="primary" @click="submit">提交草稿</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.community { padding: 16px; }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; }
.toolbar input, .toolbar select { padding: 6px 8px; }
.mine-only { display: flex; align-items: center; gap: 4px; font-size: 13px; color: #555; cursor: pointer; }
button { padding: 6px 12px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
.list { display: flex; flex-direction: column; gap: 8px; }
.card { border: 1px solid #ddd; border-radius: 6px; padding: 12px; cursor: pointer; }
.title { font-weight: 600; margin-bottom: 6px; }
.meta { display: flex; gap: 12px; color: #888; font-size: 13px; }
.tag { background: #e8f5e9; color: #2b7a4b; padding: 1px 6px; border-radius: 3px; }
.batch-bar { display: flex; gap: 16px; align-items: center; margin-bottom: 8px; font-size: 13px; color: #555; }
button.danger { background: #fff; color: #e53935; border: 1px solid #e53935; border-radius: 4px; }
.row { display: flex; gap: 8px; align-items: center; }
.card.selected { border-color: #2b7a4b; background: #f0f7f1; }
.empty { color: #999; padding: 24px; text-align: center; }
.pager { display: flex; gap: 8px; align-items: center; margin-top: 12px; }
.modal { position: fixed; inset: 0; background: rgba(0,0,0,.4); display: flex; align-items: center; justify-content: center; }
.modal-box { background: #fff; padding: 20px; border-radius: 8px; width: 480px; display: flex; flex-direction: column; gap: 10px; }
.modal-box input, .modal-box select, .modal-box textarea { padding: 8px; }
.actions { display: flex; justify-content: flex-end; gap: 8px; }
</style>
