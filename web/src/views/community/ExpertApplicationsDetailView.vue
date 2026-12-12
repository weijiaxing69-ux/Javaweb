<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getApplication, approveExpert, returnApplication } from '../../api/community'

const route = useRoute()
const applicationId = route.params.applicationId
const app = ref(null)

async function load() {
  app.value = await getApplication(applicationId)
}

async function approve() {
  const note = prompt('审核通过备注（可选）')
  if (note === null) return
  try {
    await approveExpert(applicationId, { note: note || '' })
  } catch (e) { return alert(e.message) }
  load()
}

async function reject() {
  const note = prompt('退回原因（必填）')
  if (!note) return
  try {
    await returnApplication(applicationId, { note })
  } catch (e) { return alert(e.message) }
  load()
}

onMounted(load)
</script>

<template>
  <div v-if="app" class="detail">
    <BackLink to="/community/expert-applications" label="返回申请列表" />
    <h2>专家申请 #{{ app.id }}</h2>
    <dl>
      <dt>申请人</dt><dd>#{{ app.userId }}</dd>
      <dt>专业方向</dt><dd>{{ app.direction }}</dd>
      <dt>申请简介</dt><dd>{{ app.biography }}</dd>
      <dt>状态</dt><dd>{{ app.status }}</dd>
      <dt>申请批次</dt><dd>{{ app.applicationNo }}</dd>
      <dt v-if="app.reviewNote">审核意见</dt><dd v-if="app.reviewNote">{{ app.reviewNote }}</dd>
    </dl>
    <div v-if="app.status==='PENDING'" class="ops">
      <button class="primary" @click="approve">通过</button>
      <button @click="reject">退回</button>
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
