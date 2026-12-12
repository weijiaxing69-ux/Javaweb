<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, computed, onMounted } from 'vue'
import { listExperts, batchDelete } from '../../api/community'

const items = ref([])
const total = ref(0)
const page = ref(1)
const direction = ref('')
const loading = ref(false)
const selectedIds = ref([])
const allSelected = computed(() => items.value.length > 0 && selectedIds.value.length === items.value.length)

function toggleSelect(id) {
  const i = selectedIds.value.indexOf(id)
  if (i >= 0) selectedIds.value.splice(i, 1)
  else selectedIds.value.push(id)
}
function toggleAll() {
  selectedIds.value = allSelected.value ? [] : items.value.map(e => e.id)
}
async function doBatchDelete() {
  if (!selectedIds.value.length) return
  if (!confirm(`确定删除选中的 ${selectedIds.value.length} 位专家？仅管理员可执行`)) return
  try {
    const res = await batchDelete('experts', selectedIds.value)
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
    if (direction.value) query.direction = direction.value
    const data = await listExperts(query)
    items.value = data.items
    total.value = data.total
  } finally { loading.value = false }
}

onMounted(load)
</script>

<template>
  <div class="experts">
    <BackLink to="/community" label="返回社区" />
    <div class="toolbar">
      <input v-model="direction" placeholder="搜索专业方向" @keyup.enter="page=1;load()" />
      <button @click="page=1;load()">搜索</button>
    </div>
    <div v-if="items.length" class="batch-bar">
      <label><input type="checkbox" :checked="allSelected" @change="toggleAll" /> 全选</label>
      <button v-if="selectedIds.length" class="danger" @click="doBatchDelete">批量删除({{ selectedIds.length }})</button>
    </div>

    <div v-if="loading" class="empty">加载中…</div>
    <div v-else-if="items.length===0" class="empty">暂无专家</div>
    <div v-else class="list">
      <div v-for="e in items" :key="e.id" class="card" :class="{ selected: selectedIds.includes(e.id) }" @click="$router.push(`/community/experts/${e.id}`)">
        <div class="row">
          <input type="checkbox" :checked="selectedIds.includes(e.id)" @click.stop="toggleSelect(e.id)" />
          <div class="name">{{ e.displayName || '专家' }}</div>
        </div>
        <div class="direction">{{ e.direction }}</div>
        <div class="bio">{{ e.biography }}</div>
      </div>
    </div>
    <div class="pager">
      <span>共 {{ total }} 位</span>
      <button :disabled="page<=1" @click="page--;load()">上一页</button>
      <button :disabled="page*20>=total" @click="page++;load()">下一页</button>
    </div>
  </div>
</template>

<style scoped>
.experts { padding: 16px; }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; }
input { padding: 6px 8px; }
.list { display: flex; flex-direction: column; gap: 8px; }
.card { border: 1px solid #ddd; border-radius: 6px; padding: 12px; cursor: pointer; }
.card.selected { border-color: #2b7a4b; background: #f0f7f1; }
.row { display: flex; gap: 8px; align-items: center; margin-bottom: 4px; }
.name { font-weight: 600; }
.direction { color: #2b7a4b; font-size: 13px; margin-bottom: 4px; }
.bio { color: #666; font-size: 13px; }
button { padding: 6px 12px; cursor: pointer; }
.empty { color: #999; padding: 24px; text-align: center; }
.pager { display: flex; gap: 8px; align-items: center; margin-top: 12px; }
.batch-bar { display: flex; gap: 16px; align-items: center; margin-bottom: 8px; font-size: 13px; color: #555; }
button.danger { background: #fff; color: #e53935; border: 1px solid #e53935; border-radius: 4px; }
</style>
