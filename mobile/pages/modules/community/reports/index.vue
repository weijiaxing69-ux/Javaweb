<script setup>
import { ref, computed, onMounted } from 'vue'
import { listReports, resolveReport } from '../../../../services/community/index.js'

const items = ref([])
const total = ref(0)
const page = ref(1)
const status = ref('')
const statusIndex = ref(0)
const loading = ref(false)

const statusLabel = computed(() => ['全部状态', '待处理', '已处理', '已驳回'][statusIndex.value])
const statusText = (s) => ({ PENDING: '待处理', RESOLVED: '已处理', REJECTED: '已驳回' }[s] || s)
const statusClass = (s) => ({ PENDING: 's-pending', RESOLVED: 's-resolved', REJECTED: 's-rejected' }[s] || '')

async function load() {
  loading.value = true
  try {
    const query = { page: page.value, pageSize: 10 }
    if (status.value) query.status = status.value
    const data = await listReports(query)
    items.value = data.items
    total.value = data.total
  } catch (e) {
    uni.showToast({ title: e.message, icon: 'none' })
  } finally { loading.value = false }
}

function onStatus(e) {
  const map = ['', 'PENDING', 'RESOLVED', 'REJECTED']
  statusIndex.value = Number(e.detail.value)
  status.value = map[statusIndex.value]
  page.value = 1
  load()
}

function open(id) {
  uni.navigateTo({ url: `/pages/modules/community/reports/detail?reportId=${id}` })
}

function handle(id, decision) {
  uni.showModal({
    title: decision === 'RESOLVED' ? '处理举报' : '驳回举报',
    editable: true,
    placeholderText: decision === 'RESOLVED' ? '处理意见' : '驳回原因',
    success: (res) => {
      if (!res.confirm) return
      const note = (res.content || '').trim()
      if (!note) { uni.showToast({ title: '请填写内容', icon: 'none' }); return }
      resolveReport(id, { decision, note }).then(() => {
        uni.showToast({ title: '已处理', icon: 'success' })
        load()
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

function prevPage() { if (page.value > 1) { page.value--; load() } }
function nextPage() { if (page.value * 10 < total.value) { page.value++; load() } }

onMounted(load)
</script>

<template>
  <view class="page">
    <view class="toolbar">
      <picker :range="['全部状态','待处理','已处理','已驳回']" :value="statusIndex" @change="onStatus">
        <view class="picker">{{ statusLabel }}</view>
      </picker>
    </view>

    <view v-if="loading" class="empty">加载中…</view>
    <view v-else-if="items.length === 0" class="empty">暂无举报</view>
    <view v-else class="list">
      <view v-for="r in items" :key="r.id" class="card" @click="open(r.id)">
        <view class="head">
          <text class="id">举报 #{{ r.id }}</text>
          <text class="badge" :class="statusClass(r.status)">{{ statusText(r.status) }}</text>
        </view>
        <text class="reason">{{ r.reason }}</text>
        <text class="target">{{ r.postId ? '帖子 #' + r.postId : '评论 #' + r.commentId }}</text>
        <view v-if="r.status === 'PENDING'" class="ops">
          <button size="mini" class="btn ok" @click.stop="handle(r.id, 'RESOLVED')">通过处理</button>
          <button size="mini" class="btn no" @click.stop="handle(r.id, 'REJECTED')">驳回</button>
        </view>
      </view>
    </view>

    <view class="pager">
      <button size="mini" :disabled="page<=1" @click="prevPage">上一页</button>
      <text class="pg">{{ page }} / {{ Math.max(1, Math.ceil(total/10)) }}</text>
      <button size="mini" :disabled="page*10>=total" @click="nextPage">下一页</button>
    </view>
  </view>
</template>

<style scoped>
.page { padding: 20rpx; }
.toolbar { margin-bottom: 20rpx; }
.picker { padding: 12rpx 24rpx; background: #fff; border-radius: 12rpx; box-shadow: 0 2rpx 8rpx rgba(0,0,0,.04); font-size: 28rpx; color: #333; }
.list { display: flex; flex-direction: column; gap: 20rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 24rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); }
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.id { font-size: 26rpx; color: #999; }
.badge { font-size: 22rpx; padding: 4rpx 14rpx; border-radius: 999rpx; }
.s-pending { background: #fff3e0; color: #e67e22; }
.s-resolved { background: #e8f5e9; color: #2b7a4b; }
.s-rejected { background: #ffebee; color: #e53935; }
.reason { font-size: 30rpx; font-weight: 600; color: #222; display: block; margin-bottom: 10rpx; }
.target { font-size: 26rpx; color: #888; display: block; margin-bottom: 16rpx; }
.ops { display: flex; gap: 16rpx; }
.btn { border-radius: 999rpx; padding: 0 24rpx; }
.btn.ok { background: #2b7a4b; color: #fff; }
.btn.no { background: #f5f5f5; color: #e53935; }
.empty { color: #999; padding: 100rpx; text-align: center; }
.pager { display: flex; align-items: center; justify-content: center; gap: 20rpx; margin-top: 24rpx; }
.pg { font-size: 26rpx; color: #666; }
</style>
