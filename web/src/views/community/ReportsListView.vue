<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, onMounted } from 'vue'
import { listReports, resolveReport } from '../../api/community'

const items = ref([])
const total = ref(0)
const page = ref(1)
const status = ref('')
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const query = { page: page.value }
    if (status.value) query.status = status.value
    const data = await listReports(query)
    items.value = data.items
    total.value = data.total
  } finally { loading.value = false }
}

async function resolve(id, decision) {
  const note = prompt(decision === 'RESOLVED' ? '处理意见' : '驳回原因')
  if (note === null) return
  try {
    await resolveReport(id, { decision, note })
  } catch (e) { return alert(e.message) }
  load()
}

onMounted(load)
</script>

<template>
  <div class="reports">
    <BackLink to="/community" label="返回社区" />
    <div class="toolbar">
      <select v-model="status" @change="page=1;load()">
        <option value="">全部状态</option>
        <option value="PENDING">待处理</option>
        <option value="RESOLVED">已处理</option>
        <option value="REJECTED">已驳回</option>
      </select>
    </div>
    <div v-if="loading" class="empty">加载中…</div>
    <div v-else-if="items.length===0" class="empty">暂无举报</div>
    <div v-else class="list">
      <div v-for="r in items" :key="r.id" class="card">
        <div class="reason">{{ r.reason }}</div>
        <div class="meta">
          <span>对象：{{ r.postId ? '帖子#'+r.postId : '评论#'+r.commentId }}</span>
          <span class="status">{{ r.status }}</span>
        </div>
        <div v-if="r.status==='PENDING'" class="ops">
          <button class="primary" @click="resolve(r.id,'RESOLVED')">通过处理</button>
          <button @click="resolve(r.id,'REJECTED')">驳回</button>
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
.reports { padding: 16px; }
.toolbar { margin-bottom: 12px; }
select { padding: 6px 8px; }
.list { display: flex; flex-direction: column; gap: 8px; }
.card { border: 1px solid #ddd; border-radius: 6px; padding: 12px; }
.reason { font-weight: 500; margin-bottom: 6px; }
.meta { display: flex; gap: 12px; color: #888; font-size: 13px; margin-bottom: 8px; }
.status { color: #b8860b; }
.ops { display: flex; gap: 8px; }
button { padding: 6px 12px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
.empty { color: #999; padding: 24px; text-align: center; }
.pager { display: flex; gap: 8px; align-items: center; margin-top: 12px; }
</style>
