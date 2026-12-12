<script setup>
import { ref, onMounted } from 'vue'
import { getApplication, approveExpert, returnApplication } from '../../../../services/community/index.js'

const applicationId = ref('')
const app = ref(null)
const error = ref('')

const statusText = (s) => ({ PENDING: '待审核', APPROVED: '已通过', RETURNED: '已退回', REJECTED: '已拒绝' }[s] || s)

function load() {
  getApplication(applicationId.value).then(a => {
    app.value = a
  }).catch(e => {
    error.value = e.message
    uni.showToast({ title: e.message, icon: 'none' })
  })
}

function approve() {
  uni.showModal({
    title: '通过申请',
    editable: true,
    placeholderText: '审核通过备注（可选）',
    success: (res) => {
      if (!res.confirm) return
      approveExpert(applicationId.value, { note: (res.content || '').trim() }).then(() => {
        uni.showToast({ title: '已通过', icon: 'success' })
        load()
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

function reject() {
  uni.showModal({
    title: '退回申请',
    editable: true,
    placeholderText: '退回原因（必填）',
    success: (res) => {
      if (!res.confirm) return
      const note = (res.content || '').trim()
      if (!note) { uni.showToast({ title: '请填写退回原因', icon: 'none' }); return }
      returnApplication(applicationId.value, { note }).then(() => {
        uni.showToast({ title: '已退回', icon: 'success' })
        load()
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

onMounted(() => {
  const pages = getCurrentPages()
  const cur = pages[pages.length - 1]
  applicationId.value = (cur.$page && cur.$page.options && cur.$page.options.applicationId) || cur.options?.applicationId || ''
  load()
})
</script>

<template>
  <view v-if="app" class="page">
    <view class="card">
      <view class="head">
        <text class="title">专家申请 #{{ app.id }}</text>
        <text class="badge">{{ statusText(app.status) }}</text>
      </view>
      <view class="row"><text class="k">申请人</text><text class="v">#{{ app.userId }}</text></view>
      <view class="row"><text class="k">专业方向</text><text class="v">{{ app.direction }}</text></view>
      <view class="row"><text class="k">申请简介</text><text class="v">{{ app.biography }}</text></view>
      <view class="row"><text class="k">状态</text><text class="v">{{ statusText(app.status) }}</text></view>
      <view class="row"><text class="k">申请批次</text><text class="v">{{ app.applicationNo }}</text></view>
      <view v-if="app.reviewNote" class="row"><text class="k">审核意见</text><text class="v">{{ app.reviewNote }}</text></view>
    </view>

    <view v-if="app.status === 'PENDING'" class="ops">
      <button class="btn ok" @click="approve">通过</button>
      <button class="btn no" @click="reject">退回</button>
    </view>
  </view>
  <view v-else class="empty">{{ error || '加载中…' }}</view>
</template>

<style scoped>
.page { padding: 24rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); }
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 20rpx; }
.title { font-size: 34rpx; font-weight: 600; color: #222; }
.badge { font-size: 24rpx; color: #e67e22; background: #fff3e0; padding: 4rpx 16rpx; border-radius: 999rpx; }
.row { display: flex; padding: 14rpx 0; border-bottom: 1rpx solid #f5f5f5; }
.row:last-child { border-bottom: none; }
.k { width: 200rpx; font-size: 27rpx; color: #999; }
.v { flex: 1; font-size: 28rpx; color: #333; word-break: break-all; }
.ops { display: flex; gap: 20rpx; margin-top: 28rpx; }
.btn { flex: 1; border-radius: 999rpx; }
.btn.ok { background: #2b7a4b; color: #fff; }
.btn.no { background: #f5f5f5; color: #e53935; }
.empty { color: #999; padding: 100rpx; text-align: center; }
</style>
