<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { community } from '../../api/community'

const route = useRoute()
const expertId = route.params.expertId
const expert = ref(null)

onMounted(async () => {
  try {
    expert.value = await community(`/experts/${expertId}`)
  } catch (e) { expert.value = { error: e.message } }
})
</script>

<template>
  <div v-if="expert && !expert.error" class="detail">
    <BackLink to="/community/experts" label="返回专家目录" />
    <h2>{{ expert.displayName || '专家' }}</h2>
    <dl>
      <dt>专业方向</dt><dd>{{ expert.direction }}</dd>
      <dt>简介</dt><dd>{{ expert.biography }}</dd>
      <dt>状态</dt><dd>{{ expert.status }}</dd>
      <dt>认证时间</dt><dd>{{ expert.approvedAt }}</dd>
    </dl>
  </div>
  <div v-else-if="expert" class="empty">{{ expert.error }}</div>
  <div v-else class="empty">加载中…</div>
</template>

<style scoped>
.detail { padding: 24px; }
dl { display: grid; grid-template-columns: 100px 1fr; gap: 8px 12px; }
dt { font-weight: 600; color: #888; }
dd { margin: 0; }
.empty { color: #999; padding: 24px; }
</style>
