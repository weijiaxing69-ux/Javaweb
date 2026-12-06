<script setup>
import { ref, onMounted } from 'vue'
import { community, resolveReport } from '../../../../services/community/index.js'

const reportId = ref('')
const report = ref(null)
const error = ref('')

function load() {
  community(`/reports/${reportId.value}`).then(r => {
    report.value = r
  }).catch(e => {
    error.value = e.message
    uni.showToast({ title: e.message, icon: 'none' })
  })
}

function handle(decision) {
  uni.showModal({
    title: decision === 'RESOLVED' ? '处理举报' : '驳回举报',
    editable: true,
    placeholderText: decision === 'RESOLVED' ? '处理意见' : '驳回原因',
    success: (res) => {
      if (!res.confirm) return
      const note = (res.content || '').trim()
      if (!note) { uni.showToast({ title: '请填写内容', icon: 'none' }); return }
      resolveReport(reportId.value, { decision, note }).then(() => {
        uni.showToast({ title: '已处理', icon: 'success' })
        load()
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

onMounted(() => {
  const pages = getCurrentPages()
  const cur = pages[pages.length - 1]
  reportId.value = (cur.$page && cur.$page.options && cur.$page.options.reportId) || cur.options?.reportId || ''
  load()
})
</script>

<template>
  <view v-if="report" class="page">
    <view class="card">
      <view class="head">
        <text class="title">举报 #{{ report.id }}</text>
        <text class="badge">{{ report.status }}</text>
      </view>
      <view class="row"><text class="k">举报人</text><text class="v">#{{ report.reporterId }}</text></view>
      <view class="row"><text class="k">被举报帖子</text><text class="v">#{{ report.postId || '—' }}</text></view>
      <view class="row"><text class="k">被举报评论</text><text class="v">#{{ report.commentId || '—' }}</text></view>
      <view class="row"><text class="k">原因</text><text class="v">{{ report.reason }}</text></view>
      <view class="row"><text class="k">状态</text><text class="v">{{ report.status }}</text></view>
      <view v-if="report.handleNote" class="row"><text class="k">处理意见</text><text class="v">{{ report.handleNote }}</text></view>
    </view>

    <view v-if="report.status === 'PENDING'" class="ops">
      <button class="btn ok" @click="handle('RESOLVED')">通过处理</button>
      <button class="btn no" @click="handle('REJECTED')">驳回</button>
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
