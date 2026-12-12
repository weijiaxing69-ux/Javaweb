<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, computed, onMounted } from 'vue'
import { listApplications, approveExpert, returnApplication, batchDelete } from '../../api/community'

const items = ref([])
const total = ref(0)
const page = ref(1)
const status = ref('')
const loading = ref(false)
const selectedIds = ref([])
const allSelected = computed(() => items.value.length > 0 && selectedIds.value.length === items.value.length)

function toggleSelect(id) {
  const i = selectedIds.value.indexOf(id)
  if (i >= 0) selectedIds.value.splice(i, 1)
  else selectedIds.value.push(id)
}
function toggleAll() {
  selectedIds.value = allSelected.value ? [] : items.value.map(a => a.id)
}
async function doBatchDelete() {
  if (!selectedIds.value.length) return
  if (!confirm(`确定删除选中的 ${selectedIds.value.length} 条申请？`)) return
  try {
    const res = await batchDelete('expert-applications', selectedIds.value)
    alert(`删除成功 ${res.successCount} 条${res.failures && res.failures.length ? `，失败 ${res.failures.length} 条` : ''}`)
    selectedIds.value = []
    load()
  } catch (e) { alert(e.message) }
}

async function load() {
  loading.value = true
  selectedIds.value = [] // 切页/筛选后清空选择（任务书统一规范）
  try {
    const query = { page: page.value }
    if (status.value) query.status = status.value
    const data = await listApplications(query)
    items.value = data.items
    total.value = data.total
  } finally { loading.value = false }
}

async function approve(id) {
  const note = prompt('审核通过备注（可选）')
  if (note === null) return
  await approveExpert(id, { note: note || '' })
  load()
}

async function reject(id) {
  const note = prompt('退回原因（必填）')
  if (!note) return
  await returnApplication(id, { note })
  load()
}

onMounted(load)
</script>

<template>
  <div class="applications">
    <BackLink to="/community" label="返回社区" />
    <div class="toolbar">
      <select v-model="status" @change="page=1;load()">
        <option value="">全部状态</option>
        <option value="PENDING">待审核</option>
        <option value="APPROVED">已通过</option>
        <option value="RETURNED">已退回</option>
        <option value="REJECTED">已拒绝</option>
      </select>
    </div>
    <div v-if="items.length" class="batch-bar">
      <label><input type="checkbox" :checked="allSelected" @change="toggleAll" /> 全选</label>
      <button v-if="selectedIds.length" class="danger" @click="doBatchDelete">批量删除({{ selectedIds.length }})</button>
    </div>
    <div v-if="loading" class="empty">加载中…</div>
    <div v-else-if="items.length===0" class="empty">暂无申请</div>
    <div v-else class="list">
      <div v-for="a in items" :key="a.id" class="card" :class="{ selected: selectedIds.includes(a.id) }" @click="$router.push(`/community/expert-applications/${a.id}`)">
        <div class="line">
          <input type="checkbox" :checked="selectedIds.includes(a.id)" @click.stop="toggleSelect(a.id)" />
          <span class="direction">{{ a.direction }}</span>
          <span class="status">{{ a.status }}</span>
        </div>
        <div class="bio">{{ a.biography }}</div>
        <div v-if="a.status==='PENDING'" class="ops">
          <button class="primary" @click.stop="approve(a.id)">通过</button>
          <button @click.stop="reject(a.id)">退回</button>
        </div>
      </div>
    </div>
    <div class="pager">
      <span>共 {{ total }} 条</span>
      <button :disabled="page<=1" @click="page--;load()">上一页</button>
      <button :disabled="page*20>=total" @click="page++;load()">下一页</button>
    </div>
  </div>
</template>

<style scoped>
.applications { padding: 16px; }
.toolbar { margin-bottom: 12px; }
select { padding: 6px 8px; }
.list { display: flex; flex-direction: column; gap: 8px; }
.card { border: 1px solid #ddd; border-radius: 6px; padding: 12px; cursor: pointer; }
.card.selected { border-color: #2b7a4b; background: #f0f7f1; }
.line { display: flex; gap: 12px; align-items: center; margin-bottom: 6px; }
.direction { font-weight: 600; }
.status { color: #b8860b; font-size: 13px; }
.bio { color: #666; margin-bottom: 8px; }
.ops { display: flex; gap: 8px; }
button { padding: 6px 12px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
.batch-bar { display: flex; gap: 16px; align-items: center; margin-bottom: 8px; font-size: 13px; color: #555; }
button.danger { background: #fff; color: #e53935; border: 1px solid #e53935; border-radius: 4px; }
.empty { color: #999; padding: 24px; text-align: center; }
.pager { display: flex; gap: 8px; align-items: center; margin-top: 12px; }
</style>
