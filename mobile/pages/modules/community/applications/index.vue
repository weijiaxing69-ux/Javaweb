<script setup>
import { ref, computed, onMounted } from 'vue'
import { listApplications, approveExpert, returnApplication, batchDelete } from '../../../../services/community/index.js'

const items = ref([])
const total = ref(0)
const page = ref(1)
const status = ref('')
const statusIndex = ref(0)
const loading = ref(false)
const selectedIds = ref([])
const allSelected = computed(() => items.value.length > 0 && selectedIds.value.length === items.value.length)

const statusLabel = computed(() => ['全部状态', '待审核', '已通过', '已退回', '已拒绝'][statusIndex.value])
const statusText = (s) => ({ PENDING: '待审核', APPROVED: '已通过', RETURNED: '已退回', REJECTED: '已拒绝' }[s] || s)
const statusClass = (s) => ({ PENDING: 's-pending', APPROVED: 's-approved', RETURNED: 's-returned', REJECTED: 's-rejected' }[s] || '')

async function load() {
  loading.value = true
  selectedIds.value = [] // 切页/筛选后清空选择（任务书统一规范）
  try {
    const query = { page: page.value, pageSize: 10 }
    if (status.value) query.status = status.value
    const data = await listApplications(query)
    items.value = data.items
    total.value = data.total
  } catch (e) {
    uni.showToast({ title: e.message, icon: 'none' })
  } finally { loading.value = false }
}

function toggleSelect(id) {
  const i = selectedIds.value.indexOf(id)
  if (i >= 0) selectedIds.value.splice(i, 1)
  else selectedIds.value.push(id)
}
function toggleAll() {
  selectedIds.value = allSelected.value ? [] : items.value.map(a => a.id)
}
function doBatchDelete() {
  if (!selectedIds.value.length) return
  uni.showModal({
    title: '批量删除',
    content: `确定删除选中的 ${selectedIds.value.length} 条申请？`,
    success: (res) => {
      if (!res.confirm) return
      batchDelete('expert-applications', selectedIds.value).then((r) => {
        uni.showToast({ title: `删除成功 ${r.successCount} 条${r.failures && r.failures.length ? `，失败 ${r.failures.length} 条` : ''}`, icon: 'none' })
        selectedIds.value = []
        load()
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

function onStatus(e) {
  const map = ['', 'PENDING', 'APPROVED', 'RETURNED', 'REJECTED']
  statusIndex.value = Number(e.detail.value)
  status.value = map[statusIndex.value]
  page.value = 1
  load()
}

function open(id) {
  uni.navigateTo({ url: `/pages/modules/community/applications/detail?applicationId=${id}` })
}

function approve(id) {
  uni.showModal({
    title: '通过申请',
    editable: true,
    placeholderText: '审核通过备注（可选）',
    success: (res) => {
      if (!res.confirm) return
      approveExpert(id, { note: (res.content || '').trim() }).then(() => {
        uni.showToast({ title: '已通过', icon: 'success' })
        load()
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

function reject(id) {
  uni.showModal({
    title: '退回申请',
    editable: true,
    placeholderText: '退回原因（必填）',
    success: (res) => {
      if (!res.confirm) return
      const note = (res.content || '').trim()
      if (!note) { uni.showToast({ title: '请填写退回原因', icon: 'none' }); return }
      returnApplication(id, { note }).then(() => {
        uni.showToast({ title: '已退回', icon: 'success' })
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
      <picker :range="['全部状态','待审核','已通过','已退回','已拒绝']" :value="statusIndex" @change="onStatus">
        <view class="picker">{{ statusLabel }}</view>
      </picker>
    </view>

    <view v-if="items.length" class="batch-bar">
      <view class="batch-left" @click="toggleAll">
        <view class="chk" :class="{ on: allSelected }"></view>
        <text class="batch-text">全选</text>
      </view>
      <button v-if="selectedIds.length" size="mini" class="batch-del" @click="doBatchDelete">批量删除({{ selectedIds.length }})</button>
    </view>

    <view v-if="loading" class="empty">加载中…</view>
    <view v-else-if="items.length === 0" class="empty">暂无申请</view>
    <view v-else class="list">
      <view v-for="a in items" :key="a.id" class="card" :class="{ selected: selectedIds.includes(a.id) }" @click="open(a.id)">
        <view class="chk" :class="{ on: selectedIds.includes(a.id) }" @click.stop="toggleSelect(a.id)"></view>
        <view class="card-main">
          <view class="head">
            <text class="direction">{{ a.direction }}</text>
            <text class="badge" :class="statusClass(a.status)">{{ statusText(a.status) }}</text>
          </view>
          <text class="bio">{{ a.biography }}</text>
          <text class="meta">申请人 #{{ a.userId }} · 批次 {{ a.applicationNo }}</text>
          <view v-if="a.status === 'PENDING'" class="ops">
            <button size="mini" class="btn ok" @click.stop="approve(a.id)">通过</button>
            <button size="mini" class="btn no" @click.stop="reject(a.id)">退回</button>
          </view>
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
.card { background: #fff; border-radius: 16rpx; padding: 24rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); display: flex; gap: 16rpx; align-items: flex-start; }
.card.selected { border: 2rpx solid #2b7a4b; }
.card-main { flex: 1; }
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.batch-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20rpx; }
.batch-left { display: flex; align-items: center; gap: 12rpx; }
.batch-text { font-size: 26rpx; color: #555; }
.batch-del { background: #ffebee; color: #e53935; border-radius: 999rpx; }
.chk { width: 36rpx; height: 36rpx; border-radius: 50%; border: 2rpx solid #ccc; flex-shrink: 0; }
.chk.on { background: #2b7a4b; border-color: #2b7a4b; position: relative; }
.chk.on::after { content: ''; position: absolute; left: 10rpx; top: 4rpx; width: 10rpx; height: 20rpx; border: solid #fff; border-width: 0 3rpx 3rpx 0; transform: rotate(45deg); }
.direction { font-size: 30rpx; font-weight: 600; color: #2b7a4b; }
.badge { font-size: 22rpx; padding: 4rpx 14rpx; border-radius: 999rpx; }
.s-pending { background: #fff3e0; color: #e67e22; }
.s-approved { background: #e8f5e9; color: #2b7a4b; }
.s-returned { background: #e3f2fd; color: #1976d2; }
.s-rejected { background: #ffebee; color: #e53935; }
.bio { font-size: 28rpx; color: #555; display: block; margin-bottom: 10rpx; line-height: 1.6; }
.meta { font-size: 24rpx; color: #999; display: block; margin-bottom: 16rpx; }
.ops { display: flex; gap: 16rpx; }
.btn { border-radius: 999rpx; padding: 0 24rpx; }
.btn.ok { background: #2b7a4b; color: #fff; }
.btn.no { background: #f5f5f5; color: #e53935; }
.empty { color: #999; padding: 100rpx; text-align: center; }
.pager { display: flex; align-items: center; justify-content: center; gap: 20rpx; margin-top: 24rpx; }
.pg { font-size: 26rpx; color: #666; }
</style>
