<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { community } from '../../api/community'

const route = useRoute()
const verificationId = route.params.verificationId
const verification = ref(null)

onMounted(async () => {
  try {
    verification.value = await community(`/verifications/${verificationId}`)
  } catch (e) { verification.value = { error: e.message } }
})
</script>

<template>
  <div v-if="verification && !verification.error" class="detail">
    <BackLink to="/community/verifications" label="返回复核列表" />
    <h2>专业复核 #{{ verification.id }}</h2>
    <dl>
      <dt>结论</dt><dd>{{ verification.conclusion }}</dd>
      <dt>观察对象</dt><dd>#{{ verification.observationId || '—' }}</dd>
      <dt>识别任务</dt><dd>#{{ verification.identifyTaskId || '—' }}</dd>
      <dt>确定物种</dt><dd>#{{ verification.concludedSpeciesId || '—' }}</dd>
      <dt>判断依据</dt><dd>{{ verification.opinion }}</dd>
      <dt>鉴定专家</dt><dd>#{{ verification.expertUserId }}</dd>
      <dt>时间</dt><dd>{{ verification.createdAt }}</dd>
    </dl>
  </div>
  <div v-else-if="verification" class="empty">{{ verification.error }}</div>
  <div v-else class="empty">加载中…</div>
</template>

<style scoped>
.detail { padding: 24px; }
dl { display: grid; grid-template-columns: 100px 1fr; gap: 8px 12px; }
dt { font-weight: 600; color: #888; }
dd { margin: 0; }
.empty { color: #999; padding: 24px; }
</style>
