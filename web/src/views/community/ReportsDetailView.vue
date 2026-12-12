<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { community, resolveReport } from '../../api/community'

const route = useRoute()
const reportId = route.params.reportId
const report = ref(null)

async function load() {
  report.value = await community(`/reports/${reportId}`)
}

async function resolve(decision) {
  const note = prompt(decision === 'RESOLVED' ? '处理意见' : '驳回原因')
  if (note === null) return
  try {
    await resolveReport(reportId, { decision, note })
  } catch (e) { return alert(e.message) }
  load()
}

onMounted(load)
</script>

<template>
  <div v-if="report" class="detail">
    <BackLink to="/community/reports" label="返回举报列表" />
    <h2>举报 #{{ report.id }}</h2>
    <dl>
      <dt>举报人</dt><dd>#{{ report.reporterId }}</dd>
      <dt>被举报帖子</dt><dd>#{{ report.postId || '—' }}</dd>
      <dt>被举报评论</dt><dd>#{{ report.commentId || '—' }}</dd>
      <dt>原因</dt><dd>{{ report.reason }}</dd>
      <dt>状态</dt><dd>{{ report.status }}</dd>
      <dt v-if="report.handleNote">处理意见</dt><dd v-if="report.handleNote">{{ report.handleNote }}</dd>
    </dl>
    <div v-if="report.status==='PENDING'" class="ops">
      <button class="primary" @click="resolve('RESOLVED')">通过处理</button>
      <button @click="resolve('REJECTED')">驳回</button>
    </div>
  </div>
  <div v-else class="empty">加载中…</div>
</template>

<style scoped>
.detail { padding: 24px; }
dl { display: grid; grid-template-columns: 100px 1fr; gap: 8px 12px; }
dt { font-weight: 600; color: #888; }
dd { margin: 0; }
.ops { display: flex; gap: 8px; margin-top: 16px; }
button { padding: 8px 16px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
.empty { color: #999; padding: 24px; }
</style>
