<script setup>
import { ref, onMounted } from 'vue'
import { community } from '../../../../services/community/index.js'

const expertId = ref('')
const expert = ref(null)
const error = ref('')

const statusText = (s) => ({ ACTIVE: '在职', SUSPENDED: '已停用' }[s] || s)

onMounted(() => {
  const pages = getCurrentPages()
  const cur = pages[pages.length - 1]
  expertId.value = (cur.$page && cur.$page.options && cur.$page.options.expertId) || cur.options?.expertId || ''
  community(`/experts/${expertId.value}`).then(e => {
    expert.value = e
  }).catch(e => {
    error.value = e.message
    uni.showToast({ title: e.message, icon: 'none' })
  })
})
</script>

<template>
  <view v-if="expert" class="page">
    <view class="card">
      <view class="profile">
        <view class="avatar">{{ (expert.displayName || '专').slice(0, 1) }}</view>
        <view class="pinfo">
          <text class="name">{{ expert.displayName || '专家' }}</text>
          <text class="status">{{ statusText(expert.status) }}</text>
        </view>
      </view>
      <view class="row"><text class="k">专业方向</text><text class="v">{{ expert.direction }}</text></view>
      <view class="row"><text class="k">简介</text><text class="v">{{ expert.biography }}</text></view>
      <view class="row"><text class="k">状态</text><text class="v">{{ statusText(expert.status) }}</text></view>
      <view class="row"><text class="k">认证时间</text><text class="v">{{ expert.approvedAt || '—' }}</text></view>
    </view>
  </view>
  <view v-else class="empty">{{ error || '加载中…' }}</view>
</template>

<style scoped>
.page { padding: 24rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); }
.profile { display: flex; align-items: center; gap: 24rpx; padding-bottom: 24rpx; border-bottom: 1rpx solid #f5f5f5; margin-bottom: 8rpx; }
.avatar { width: 120rpx; height: 120rpx; border-radius: 50%; background: linear-gradient(135deg, #2b7a4b, #4caf7d); color: #fff; display: flex; align-items: center; justify-content: center; font-size: 48rpx; font-weight: 600; }
.pinfo { display: flex; flex-direction: column; gap: 10rpx; }
.name { font-size: 38rpx; font-weight: 600; color: #222; }
.status { font-size: 24rpx; color: #2b7a4b; background: #e8f5e9; padding: 4rpx 16rpx; border-radius: 999rpx; align-self: flex-start; }
.row { display: flex; padding: 16rpx 0; border-bottom: 1rpx solid #f5f5f5; }
.row:last-child { border-bottom: none; }
.k { width: 200rpx; font-size: 27rpx; color: #999; }
.v { flex: 1; font-size: 28rpx; color: #333; word-break: break-all; }
.empty { color: #999; padding: 100rpx; text-align: center; }
</style>
