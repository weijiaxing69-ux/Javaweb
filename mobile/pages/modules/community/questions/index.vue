<script setup>
import { ref, computed, onMounted } from 'vue'
import { listQuestions, acceptQuestion, rejectQuestion, assignQuestion, listExperts, batchDelete } from '../../../../services/community/index.js'

const items = ref([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const selectedIds = ref([])
const allSelected = computed(() => items.value.length > 0 && selectedIds.value.length === items.value.length)

// 分派弹层
const showAssign = ref(false)
const assignQuestionId = ref(null)
const experts = ref([])
const expertNames = ref([])
const expertIndex = ref(0)

const statusText = (s) => ({ UNASSIGNED: '待分派', PENDING_ACCEPT: '待接收', PROCESSING: '处理中', WAITING_SUPPLEMENT: '待补充', ANSWERED: '已答复', CLOSED: '已关闭' }[s] || s)
const statusClass = (s) => ({ UNASSIGNED: 's-unassigned', PENDING_ACCEPT: 's-pending', PROCESSING: 's-processing', WAITING_SUPPLEMENT: 's-waiting', ANSWERED: 's-answered', CLOSED: 's-closed' }[s] || '')

async function load() {
  loading.value = true
  selectedIds.value = [] // 切页/筛选后清空选择（任务书统一规范）
  try {
    const data = await listQuestions({ page: page.value, pageSize: 10 })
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
  selectedIds.value = allSelected.value ? [] : items.value.map(q => q.id)
}
function doBatchDelete() {
  if (!selectedIds.value.length) return
  uni.showModal({
    title: '批量删除',
    content: `确定删除选中的 ${selectedIds.value.length} 条问题？`,
    success: (res) => {
      if (!res.confirm) return
      batchDelete('expert-questions', selectedIds.value).then((r) => {
        uni.showToast({ title: `删除成功 ${r.successCount} 条${r.failures && r.failures.length ? `，失败 ${r.failures.length} 条` : ''}`, icon: 'none' })
        selectedIds.value = []
        load()
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

async function loadExperts() {
  try {
    const data = await listExperts({ pageSize: 100 })
    experts.value = data.items
    expertNames.value = data.items.map(e => (e.displayName || '专家') + ' · ' + e.direction)
  } catch (e) { uni.showToast({ title: e.message, icon: 'none' }) }
}

function open(id) {
  uni.navigateTo({ url: `/pages/modules/community/questions/detail?questionId=${id}` })
}
function ask() {
  uni.navigateTo({ url: '/pages/modules/community/questions/form' })
}
function accept(id) {
  acceptQuestion(id).then(() => load()).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}
function reject(id) {
  rejectQuestion(id).then(() => load()).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}
function openAssign(id) {
  assignQuestionId.value = id
  expertIndex.value = 0
  loadExperts()
  showAssign.value = true
}
function onPickExpert(e) {
  expertIndex.value = Number(e.detail.value)
}
function doAssign() {
  const expert = experts.value[expertIndex.value]
  if (!expert) { uni.showToast({ title: '请选择专家', icon: 'none' }); return }
  assignQuestion(assignQuestionId.value, { expertProfileId: expert.id }).then(() => {
    showAssign.value = false
    uni.showToast({ title: '已分派', icon: 'success' })
    load()
  }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}
function nextPage() {
  if (page.value * 10 < total.value) { page.value++; load() }
}
function prevPage() {
  if (page.value > 1) { page.value--; load() }
}

onMounted(load)
</script>

<template>
  <view class="page">
    <view class="toolbar">
      <text class="hint">专家问答</text>
      <button class="primary" size="mini" @click="ask">＋ 我要提问</button>
    </view>

    <view v-if="items.length" class="batch-bar">
      <view class="batch-left" @click="toggleAll">
        <view class="chk" :class="{ on: allSelected }"></view>
        <text class="batch-text">全选</text>
      </view>
      <button v-if="selectedIds.length" size="mini" class="batch-del" @click="doBatchDelete">批量删除({{ selectedIds.length }})</button>
    </view>

    <view v-if="loading" class="empty">加载中…</view>
    <view v-else-if="items.length===0" class="empty">
      <text class="empty-icon">💬</text>
      <text class="empty-text">暂无问题</text>
    </view>
    <view v-else class="list">
      <view v-for="q in items" :key="q.id" class="card" :class="{ selected: selectedIds.includes(q.id) }" @click="open(q.id)">
        <view class="chk" :class="{ on: selectedIds.includes(q.id) }" @click.stop="toggleSelect(q.id)"></view>
        <view class="card-main">
          <view class="head">
            <text class="title">{{ q.title }}</text>
            <text class="badge" :class="statusClass(q.status)">{{ statusText(q.status) }}</text>
          </view>
          <view v-if="q.status==='UNASSIGNED'" class="ops">
            <button size="mini" class="btn assign" @click.stop="openAssign(q.id)">分派</button>
          </view>
          <view v-if="q.status==='PENDING_ACCEPT'" class="ops">
            <button size="mini" class="btn ok" @click.stop="accept(q.id)">接收</button>
            <button size="mini" class="btn no" @click.stop="reject(q.id)">拒收</button>
          </view>
        </view>
      </view>
    </view>

    <view class="pager">
      <button size="mini" :disabled="page<=1" @click="prevPage">上一页</button>
      <text class="pg">{{ page }} / {{ Math.max(1, Math.ceil(total/10)) }}</text>
      <button size="mini" :disabled="page*10>=total" @click="nextPage">下一页</button>
    </view>

    <view v-if="showAssign" class="mask" @click="showAssign=false">
      <view class="sheet" @click.stop>
        <text class="sheet-title">分派给专家</text>
        <picker :range="expertNames" :value="expertIndex" @change="onPickExpert">
          <view class="field">{{ expertNames.length ? expertNames[expertIndex] : '加载专家中…' }}</view>
        </picker>
        <view class="sheet-ops">
          <button size="mini" class="cancel" @click="showAssign=false">取消</button>
          <button size="mini" class="primary" @click="doAssign">确认分派</button>
        </view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.page { padding: 20rpx; background: #f6f8f7; min-height: 100vh; }
.toolbar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20rpx; }
.hint { font-weight: 600; font-size: 30rpx; color: #333; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; padding: 0 24rpx; }
.list { display: flex; flex-direction: column; gap: 20rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 24rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); display: flex; gap: 16rpx; align-items: flex-start; }
.card.selected { border: 2rpx solid #2b7a4b; }
.card-main { flex: 1; }
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16rpx; margin-bottom: 12rpx; }
.batch-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20rpx; }
.batch-left { display: flex; align-items: center; gap: 12rpx; }
.batch-text { font-size: 26rpx; color: #555; }
.batch-del { background: #ffebee; color: #e53935; border-radius: 999rpx; }
.chk { width: 36rpx; height: 36rpx; border-radius: 50%; border: 2rpx solid #ccc; flex-shrink: 0; }
.chk.on { background: #2b7a4b; border-color: #2b7a4b; position: relative; }
.chk.on::after { content: ''; position: absolute; left: 10rpx; top: 4rpx; width: 10rpx; height: 20rpx; border: solid #fff; border-width: 0 3rpx 3rpx 0; transform: rotate(45deg); }
.title { font-weight: 600; font-size: 30rpx; color: #222; flex: 1; line-height: 1.4; }
.badge { font-size: 22rpx; padding: 4rpx 14rpx; border-radius: 999rpx; flex-shrink: 0; }
.s-unassigned { background: #eceff1; color: #607d8b; }
.s-pending { background: #fff3e0; color: #e67e22; }
.s-processing { background: #e3f2fd; color: #1976d2; }
.s-waiting { background: #fff8e1; color: #f9a825; }
.s-answered { background: #e8f5e9; color: #2b7a4b; }
.s-closed { background: #eceff1; color: #607d8b; }
.ops { display: flex; gap: 16rpx; margin-top: 8rpx; }
.btn { border-radius: 999rpx; padding: 0 24rpx; }
.btn.ok { background: #2b7a4b; color: #fff; }
.btn.no { background: #f5f5f5; color: #e53935; }
.btn.assign { background: #e3f2fd; color: #1976d2; }
.empty { color: #999; padding: 120rpx 60rpx; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 12rpx; }
.empty-icon { font-size: 72rpx; }
.empty-text { font-size: 28rpx; }
.pager { display: flex; align-items: center; justify-content: center; gap: 20rpx; margin-top: 24rpx; }
.pg { font-size: 26rpx; color: #666; }
.mask { position: fixed; inset: 0; background: rgba(0,0,0,.45); z-index: 99; display: flex; align-items: flex-end; }
.sheet { background: #fff; width: 100%; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 32rpx 48rpx; }
.sheet-title { font-size: 34rpx; font-weight: 600; color: #222; display: block; margin-bottom: 24rpx; text-align: center; }
.field { padding: 20rpx; background: #f7f8fa; border-radius: 12rpx; font-size: 28rpx; color: #333; }
.sheet-ops { display: flex; gap: 20rpx; margin-top: 32rpx; }
.sheet-ops button { flex: 1; }
.cancel { background: #f5f5f5; color: #666; }
</style>
