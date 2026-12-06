<script setup>
import { ref, computed, onMounted } from 'vue'
import { listPosts, batchDelete } from '../../../../services/community/index.js'

const items = ref([])
const total = ref(0)
const page = ref(1)
const category = ref('')
const categoryIndex = ref(0)
const mineOnly = ref(false)
const loading = ref(false)
const selectedIds = ref([])
const allSelected = computed(() => items.value.length > 0 && selectedIds.value.length === items.value.length)

const categoryLabel = computed(() => ['全部', '观察笔记', '科普分享', '求鉴定'][categoryIndex.value])

function toggleSelect(id) {
  const i = selectedIds.value.indexOf(id)
  if (i >= 0) selectedIds.value.splice(i, 1)
  else selectedIds.value.push(id)
}
function toggleAll() {
  selectedIds.value = allSelected.value ? [] : items.value.map(p => p.id)
}
function doBatchDelete() {
  if (!selectedIds.value.length) return
  uni.showModal({
    title: '批量删除',
    content: `确定删除选中的 ${selectedIds.value.length} 条帖子？删除后不可恢复`,
    success: (res) => {
      if (!res.confirm) return
      batchDelete('posts', selectedIds.value).then((r) => {
        uni.showToast({ title: `删除成功 ${r.successCount} 条${r.failures && r.failures.length ? `，失败 ${r.failures.length} 条` : ''}`, icon: 'none' })
        selectedIds.value = []
        load()
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

async function load() {
  loading.value = true
  selectedIds.value = [] // 切页/筛选后清空选择（任务书统一规范）
  try {
    const query = { page: page.value, pageSize: 10 }
    if (category.value) query.category = category.value
    if (mineOnly.value) query.mine = 'true'
    const data = await listPosts(query)
    items.value = data.items
    total.value = data.total
  } catch (e) {
    uni.showToast({ title: e.message, icon: 'none' })
  } finally { loading.value = false }
}

function open(id) {
  uni.navigateTo({ url: `/pages/modules/community/posts/detail?postId=${id}` })
}
function publish() {
  uni.navigateTo({ url: '/pages/modules/community/posts/form' })
}
function onCategory(e) {
  const map = ['', 'NOTE', 'SCIENCE', 'IDENTIFICATION']
  categoryIndex.value = Number(e.detail.value)
  category.value = map[categoryIndex.value]
  page.value = 1
  load()
}
function categoryText(c) {
  return { NOTE: '观察笔记', SCIENCE: '科普分享', IDENTIFICATION: '求鉴定' }[c] || c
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
      <picker :range="['全部','观察笔记','科普分享','求鉴定']" :value="categoryIndex" @change="onCategory">
        <view class="picker">{{ categoryLabel }} ▾</view>
      </picker>
      <view class="mine-toggle" :class="{ on: mineOnly }" @click="mineOnly=!mineOnly;page=1;load()">我的</view>
      <button class="primary" size="mini" @click="publish">＋ 发帖</button>
    </view>

    <view v-if="items.length" class="batch-bar">
      <view class="batch-left" @click="toggleAll">
        <view class="chk" :class="{ on: allSelected }"></view>
        <text class="batch-text">全选</text>
      </view>
      <button v-if="selectedIds.length" size="mini" class="batch-del" @click="doBatchDelete">批量删除({{ selectedIds.length }})</button>
    </view>

    <view v-if="loading" class="empty">加载中…</view>
    <view v-else-if="items.length === 0" class="empty">
      <text class="empty-icon">🌿</text>
      <text class="empty-text">暂无帖子</text>
    </view>
    <view v-else class="list">
      <view v-for="p in items" :key="p.id" class="card" :class="{ selected: selectedIds.includes(p.id) }" @click="open(p.id)">
        <view class="chk" :class="{ on: selectedIds.includes(p.id) }" @click.stop="toggleSelect(p.id)"></view>
        <view class="card-main">
          <text class="title">{{ p.title || '（无标题）' }}</text>
          <view class="meta">
            <text class="tag">{{ categoryText(p.category) }}</text>
            <text class="stat">👍 {{ p.likeCount }}</text>
            <text class="stat">💬 {{ p.commentCount }}</text>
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
.page { padding: 20rpx; background: #f6f8f7; min-height: 100vh; }
.toolbar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20rpx; }
.picker { padding: 12rpx 24rpx; background: #fff; border-radius: 999rpx; box-shadow: 0 2rpx 8rpx rgba(0,0,0,.04); font-size: 28rpx; color: #333; }
.mine-toggle { padding: 8rpx 22rpx; border-radius: 999rpx; background: #fff; border: 2rpx solid #ddd; font-size: 24rpx; color: #888; }
.mine-toggle.on { background: #2b7a4b; border-color: #2b7a4b; color: #fff; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; padding: 0 24rpx; }
.list { display: flex; flex-direction: column; gap: 20rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 24rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); display: flex; gap: 16rpx; align-items: flex-start; }
.card.selected { border: 2rpx solid #2b7a4b; }
.card-main { flex: 1; }
.title { font-weight: 600; font-size: 30rpx; color: #222; display: block; margin-bottom: 14rpx; }
.batch-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20rpx; }
.batch-left { display: flex; align-items: center; gap: 12rpx; }
.batch-text { font-size: 26rpx; color: #555; }
.batch-del { background: #ffebee; color: #e53935; border-radius: 999rpx; }
.chk { width: 36rpx; height: 36rpx; border-radius: 50%; border: 2rpx solid #ccc; flex-shrink: 0; }
.chk.on { background: #2b7a4b; border-color: #2b7a4b; position: relative; }
.chk.on::after { content: ''; position: absolute; left: 10rpx; top: 4rpx; width: 10rpx; height: 20rpx; border: solid #fff; border-width: 0 3rpx 3rpx 0; transform: rotate(45deg); }
.meta { display: flex; gap: 20rpx; color: #999; font-size: 24rpx; align-items: center; }
.tag { background: #e8f5e9; color: #2b7a4b; padding: 2rpx 14rpx; border-radius: 999rpx; }
.stat { color: #888; }
.empty { color: #999; padding: 120rpx 60rpx; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 12rpx; }
.empty-icon { font-size: 72rpx; }
.empty-text { font-size: 28rpx; }
.pager { display: flex; align-items: center; justify-content: center; gap: 20rpx; margin-top: 24rpx; }
.pg { font-size: 26rpx; color: #666; }
</style>
