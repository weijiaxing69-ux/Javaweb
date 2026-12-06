<script setup>
import { ref, onMounted } from 'vue'
import { community } from '../../../../services/community/index.js'

const verificationId = ref('')
const verification = ref(null)
const error = ref('')

const conclusionText = (c) => ({ CONFIRMED: '确认', NEED_MATERIAL: '需补充材料', UNCERTAIN: '暂不能确定' }[c] || c)

onMounted(() => {
  const pages = getCurrentPages()
  const cur = pages[pages.length - 1]
  verificationId.value = (cur.$page && cur.$page.options && cur.$page.options.verificationId) || cur.options?.verificationId || ''
  community(`/verifications/${verificationId.value}`).then(v => {
    verification.value = v
  }).catch(e => {
    error.value = e.message
    uni.showToast({ title: e.message, icon: 'none' })
  })
})
</script>

<template>
  <view v-if="verification" class="page">
    <view class="card">
      <view class="head">
        <text class="title">专业复核 #{{ verification.id }}</text>
        <text class="badge">{{ conclusionText(verification.conclusion) }}</text>
      </view>
      <view class="row"><text class="k">结论</text><text class="v">{{ conclusionText(verification.conclusion) }}</text></view>
      <view class="row"><text class="k">观察对象</text><text class="v">#{{ verification.observationId || '—' }}</text></view>
      <view class="row"><text class="k">识别任务</text><text class="v">#{{ verification.identifyTaskId || '—' }}</text></view>
      <view class="row"><text class="k">确定物种</text><text class="v">#{{ verification.concludedSpeciesId || '—' }}</text></view>
      <view class="row"><text class="k">判断依据</text><text class="v">{{ verification.opinion }}</text></view>
      <view class="row"><text class="k">鉴定专家</text><text class="v">#{{ verification.expertUserId }}</text></view>
      <view class="row"><text class="k">时间</text><text class="v">{{ verification.createdAt }}</text></view>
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
