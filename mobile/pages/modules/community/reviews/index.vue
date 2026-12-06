<script setup>
import { ref, onMounted } from 'vue'
import { listContentReviews, decideContent, listPosts } from '../../../../services/community/index.js'

const items = ref([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const showDecide = ref(false)
const pendingPosts = ref([])
const pendingIndex = ref(-1)
const decideForm = ref({ targetType: 'POST_REVISION', targetId: '', decision: 'APPROVE', reason: '' })

const targetTypeText = (t) => ({ POST_REVISION: '帖子版本', ARTICLE: '科普文章', SPECIES: '物种', SAMPLE: '样本' }[t] || t)
const decisionText = (d) => ({ APPROVE: '通过', RETURN: '退回修改', REJECT: '驳回', OFFLINE: '下架' }[d] || d)
const decisionClass = (d) => ({ APPROVE: 'd-approve', RETURN: 'd-return', REJECT: 'd-reject', OFFLINE: 'd-offline' }[d] || '')

async function load() {
  loading.value = true
  try {
    const data = await listContentReviews({ page: page.value, pageSize: 10 })
    items.value = data.items
    total.value = data.total
  } catch (e) {
    uni.showToast({ title: e.message, icon: 'none' })
  } finally { loading.value = false }
}

async function loadPending() {
  try {
    const data = await listPosts({ pageSize: 100 })
    pendingPosts.value = data.items.filter(p => p.status === 'PENDING' || p.status === 'RETURNED')
  } catch (e) { /* 忽略 */ }
}

function openDecide() {
  decideForm.value = { targetType: 'POST_REVISION', targetId: '', decision: 'APPROVE', reason: '' }
  pendingIndex.value = -1
  loadPending()
  showDecide.value = true
}

function onPickPending(e) {
  pendingIndex.value = Number(e.detail.value)
  const p = pendingPosts.value[pendingIndex.value]
  if (p) decideForm.value.targetId = String(p.id)
}

function submitDecide() {
  if (!decideForm.value.targetId) { uni.showToast({ title: '请选择审核对象', icon: 'none' }); return }
  if (!decideForm.value.reason.trim()) { uni.showToast({ title: '请填写审核意见', icon: 'none' }); return }
  decideContent(decideForm.value).then(() => {
    showDecide.value = false
    uni.showToast({ title: '已提交审核', icon: 'success' })
    load()
  }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

function openDetail(id) {
  uni.navigateTo({ url: `/pages/modules/community/reviews/detail?reviewId=${id}` })
}

function prevPage() { if (page.value > 1) { page.value--; load() } }
function nextPage() { if (page.value * 10 < total.value) { page.value++; load() } }

onMounted(load)
</script>

<template>
  <view class="page">
    <view class="toolbar">
      <button class="primary" size="mini" @click="openDecide">内容审核</button>
    </view>

    <view v-if="loading" class="empty">加载中…</view>
    <view v-else-if="items.length === 0" class="empty">暂无审核记录</view>
    <view v-else class="list">
      <view v-for="r in items" :key="r.id" class="card" @click="openDetail(r.id)">
        <view class="head">
          <text class="tag">{{ targetTypeText(r.targetType) }}</text>
          <text class="badge" :class="decisionClass(r.decision)">{{ decisionText(r.decision) }}</text>
        </view>
        <text class="target">对象 #{{ r.targetId }}</text>
        <text class="reason">{{ r.reason }}</text>
      </view>
    </view>

    <view class="pager">
      <button size="mini" :disabled="page<=1" @click="prevPage">上一页</button>
      <text class="pg">{{ page }} / {{ Math.max(1, Math.ceil(total/10)) }}</text>
      <button size="mini" :disabled="page*10>=total" @click="nextPage">下一页</button>
    </view>

    <view v-if="showDecide" class="mask" @click="showDecide=false">
      <view class="sheet" @click.stop>
        <text class="sheet-title">内容审核</text>

        <text class="label">审核对象类型</text>
        <picker :range="['帖子版本','科普文章','物种','样本']" @change="(e)=>{decideForm.targetType=['POST_REVISION','ARTICLE','SPECIES','SAMPLE'][Number(e.detail.value)]}">
          <view class="field">{{ targetTypeText(decideForm.targetType) }}</view>
        </picker>

        <text class="label">待审核帖子（可选快捷选择）</text>
        <picker :range="pendingPosts.map(p => '#'+p.id+' · '+(p.title||'（无标题）'))" :value="pendingIndex" @change="onPickPending">
          <view class="field">{{ pendingPosts.length ? (pendingIndex>=0 ? pendingPosts[pendingIndex].title || ('#'+pendingPosts[pendingIndex].id) : '点击选择待审帖子') : '暂无可审帖子' }}</view>
        </picker>

        <text class="label">对象编号</text>
        <input class="input" v-model="decideForm.targetId" placeholder="targetId / 帖子 id" />

        <text class="label">审核决定</text>
        <picker :range="['通过','退回修改','驳回','下架']" @change="(e)=>{decideForm.decision=['APPROVE','RETURN','REJECT','OFFLINE'][Number(e.detail.value)]}">
          <view class="field">{{ decisionText(decideForm.decision) }}</view>
        </picker>

        <text class="label">审核意见</text>
        <textarea class="textarea" v-model="decideForm.reason" placeholder="审核意见" />

        <view class="sheet-ops">
          <button size="mini" class="cancel" @click="showDecide=false">取消</button>
          <button size="mini" class="primary" @click="submitDecide">提交审核</button>
        </view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.page { padding: 20rpx; }
.toolbar { display: flex; justify-content: flex-end; margin-bottom: 20rpx; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; padding: 0 24rpx; }
.list { display: flex; flex-direction: column; gap: 20rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 24rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); }
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.tag { font-size: 24rpx; background: #e8f5e9; color: #2b7a4b; padding: 4rpx 14rpx; border-radius: 999rpx; }
.badge { font-size: 22rpx; padding: 4rpx 14rpx; border-radius: 999rpx; }
.d-approve { background: #e8f5e9; color: #2b7a4b; }
.d-return { background: #fff3e0; color: #e67e22; }
.d-reject { background: #ffebee; color: #e53935; }
.d-offline { background: #eceff1; color: #607d8b; }
.target { font-size: 26rpx; color: #888; display: block; margin-bottom: 8rpx; }
.reason { font-size: 28rpx; color: #555; display: block; }
.empty { color: #999; padding: 100rpx; text-align: center; }
.pager { display: flex; align-items: center; justify-content: center; gap: 20rpx; margin-top: 24rpx; }
.pg { font-size: 26rpx; color: #666; }
.mask { position: fixed; inset: 0; background: rgba(0,0,0,.45); z-index: 99; display: flex; align-items: flex-end; }
.sheet { background: #fff; width: 100%; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 32rpx 48rpx; }
.sheet-title { font-size: 34rpx; font-weight: 600; color: #222; display: block; margin-bottom: 24rpx; text-align: center; }
.label { font-size: 26rpx; color: #888; display: block; margin: 20rpx 0 10rpx; }
.field { padding: 20rpx; background: #f7f8fa; border-radius: 12rpx; font-size: 28rpx; color: #333; }
.input, .textarea { width: 100%; box-sizing: border-box; padding: 20rpx; background: #f7f8fa; border-radius: 12rpx; font-size: 28rpx; }
.textarea { height: 160rpx; }
.sheet-ops { display: flex; gap: 20rpx; margin-top: 32rpx; }
.sheet-ops button { flex: 1; }
.cancel { background: #f5f5f5; color: #666; }
</style>
