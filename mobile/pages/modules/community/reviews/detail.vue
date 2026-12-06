<script setup>
import { ref, onMounted } from 'vue'
import { community } from '../../../../services/community/index.js'

const reviewId = ref('')
const review = ref(null)
const error = ref('')

const targetTypeText = (t) => ({ POST_REVISION: '帖子版本', ARTICLE: '科普文章', SPECIES: '物种', SAMPLE: '样本' }[t] || t)
const decisionText = (d) => ({ APPROVE: '通过', RETURN: '退回修改', REJECT: '驳回', OFFLINE: '下架' }[d] || d)

onMounted(() => {
  const pages = getCurrentPages()
  const cur = pages[pages.length - 1]
  reviewId.value = (cur.$page && cur.$page.options && cur.$page.options.reviewId) || cur.options?.reviewId || ''
  community(`/content-reviews/${reviewId.value}`).then(r => {
    review.value = r
  }).catch(e => {
    error.value = e.message
    uni.showToast({ title: e.message, icon: 'none' })
  })
})
</script>

<template>
  <view v-if="review" class="page">
    <view class="card">
      <view class="head">
        <text class="title">审核记录 #{{ review.id }}</text>
        <text class="badge">{{ decisionText(review.decision) }}</text>
      </view>
      <view class="row"><text class="k">对象类型</text><text class="v">{{ targetTypeText(review.targetType) }}</text></view>
      <view class="row"><text class="k">对象编号</text><text class="v">{{ review.targetId }}</text></view>
      <view class="row"><text class="k">审核决定</text><text class="v">{{ decisionText(review.decision) }}</text></view>
      <view class="row"><text class="k">审核人</text><text class="v">#{{ review.reviewerId }}</text></view>
      <view class="row"><text class="k">审核意见</text><text class="v">{{ review.reason }}</text></view>
      <view class="row"><text class="k">审核时间</text><text class="v">{{ review.createdAt }}</text></view>
    </view>
  </view>
  <view v-else class="empty">{{ error || '加载中…' }}</view>
</template>

<style scoped>
.page { padding: 24rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); }
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 20rpx; }
.title { font-size: 34rpx; font-weight: 600; color: #222; }
.badge { font-size: 24rpx; color: #2b7a4b; background: #e8f5e9; padding: 4rpx 16rpx; border-radius: 999rpx; }
.row { display: flex; padding: 14rpx 0; border-bottom: 1rpx solid #f5f5f5; }
.row:last-child { border-bottom: none; }
.k { width: 200rpx; font-size: 27rpx; color: #999; }
.v { flex: 1; font-size: 28rpx; color: #333; word-break: break-all; }
.empty { color: #999; padding: 100rpx; text-align: center; }
</style>
