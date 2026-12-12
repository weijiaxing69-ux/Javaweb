<script setup>
import { ref, onMounted } from 'vue'
import { listExperts } from '../../../../services/community/index.js'

const items = ref([])
const total = ref(0)
const page = ref(1)
const direction = ref('')
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const query = { page: page.value, pageSize: 10 }
    if (direction.value) query.direction = direction.value
    const data = await listExperts(query)
    items.value = data.items
    total.value = data.total
  } catch (e) {
    uni.showToast({ title: e.message, icon: 'none' })
  } finally { loading.value = false }
}

function search() {
  page.value = 1
  load()
}

function clear() {
  direction.value = ''
  page.value = 1
  load()
}

function open(id) {
  uni.navigateTo({ url: `/pages/modules/community/experts/detail?expertId=${id}` })
}

function prevPage() { if (page.value > 1) { page.value--; load() } }
function nextPage() { if (page.value * 10 < total.value) { page.value++; load() } }

onMounted(load)
</script>

<template>
  <view class="page">
    <view class="search">
      <input class="search-input" v-model="direction" placeholder="搜索专业方向" confirm-type="search" @confirm="search" />
      <button size="mini" class="search-btn" @click="search">搜索</button>
      <button v-if="direction" size="mini" class="clear-btn" @click="clear">清空</button>
    </view>

    <view v-if="loading" class="empty">加载中…</view>
    <view v-else-if="items.length === 0" class="empty">暂无专家</view>
    <view v-else class="list">
      <view v-for="e in items" :key="e.id" class="card" @click="open(e.id)">
        <view class="avatar">{{ (e.displayName || '专').slice(0, 1) }}</view>
        <view class="info">
          <text class="name">{{ e.displayName || '专家' }}</text>
          <text class="direction">{{ e.direction }}</text>
          <text class="bio">{{ e.biography }}</text>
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
.search { display: flex; align-items: center; gap: 16rpx; margin-bottom: 24rpx; }
.search-input { flex: 1; padding: 16rpx 24rpx; background: #fff; border-radius: 999rpx; box-shadow: 0 2rpx 8rpx rgba(0,0,0,.04); font-size: 28rpx; }
.search-btn { background: #2b7a4b; color: #fff; border-radius: 999rpx; padding: 0 28rpx; }
.clear-btn { background: #f5f5f5; color: #666; border-radius: 999rpx; }
.list { display: flex; flex-direction: column; gap: 20rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 24rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); display: flex; gap: 20rpx; }
.avatar { width: 88rpx; height: 88rpx; border-radius: 50%; background: linear-gradient(135deg, #2b7a4b, #4caf7d); color: #fff; display: flex; align-items: center; justify-content: center; font-size: 36rpx; font-weight: 600; flex-shrink: 0; }
.info { flex: 1; display: flex; flex-direction: column; }
.name { font-size: 30rpx; font-weight: 600; color: #222; margin-bottom: 6rpx; }
.direction { font-size: 26rpx; color: #2b7a4b; margin-bottom: 8rpx; }
.bio { font-size: 25rpx; color: #888; line-height: 1.5; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.empty { color: #999; padding: 100rpx; text-align: center; }
.pager { display: flex; align-items: center; justify-content: center; gap: 20rpx; margin-top: 24rpx; }
.pg { font-size: 26rpx; color: #666; }
</style>
