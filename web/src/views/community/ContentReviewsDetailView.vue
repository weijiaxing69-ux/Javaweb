<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { community } from '../../api/community'

const route = useRoute()
const reviewId = route.params.reviewId
const review = ref(null)

onMounted(async () => {
  try {
    review.value = await community(`/content-reviews/${reviewId}`)
  } catch (e) { review.value = { error: e.message } }
})
</script>

<template>
  <div class="detail">
    <BackLink to="/community/content-reviews" label="返回审核列表" />
    <div v-if="review && !review.error">
      <h2>审核记录 #{{ review.id }}</h2>
      <dl>
        <dt>对象类型</dt><dd>{{ review.targetType }}</dd>
        <dt>对象编号</dt><dd>{{ review.targetId }}</dd>
        <dt>审核决定</dt><dd>{{ review.decision }}</dd>
        <dt>审核人</dt><dd>#{{ review.reviewerId }}</dd>
        <dt>审核意见</dt><dd>{{ review.reason }}</dd>
        <dt>审核时间</dt><dd>{{ review.createdAt }}</dd>
      </dl>
    </div>
    <div v-else-if="review" class="empty">{{ review.error }}</div>
    <div v-else class="empty">加载中…</div>
  </div>
</template>

<style scoped>
.detail { padding: 24px; }
dl { display: grid; grid-template-columns: 100px 1fr; gap: 8px 12px; }
dt { font-weight: 600; color: #888; }
dd { margin: 0; }
.empty { color: #999; padding: 24px; }
</style>
