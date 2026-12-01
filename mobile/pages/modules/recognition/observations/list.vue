<script setup>
import { ref } from 'vue'
import { onLoad, onReachBottom } from '@dcloudio/uni-app'
import { batchDeleteObservations, listObservations } from '../../../../services/recognition/observations.js'

const items = ref([])
const page = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(false)
const selected = ref([])

async function load(reset = false) {
  if (loading.value) return
  if (reset) page.value = 1
  loading.value = true
  try {
    const data = await listObservations({ page: page.value, pageSize })
    items.value = reset ? data.items : [...items.value, ...data.items]
    total.value = data.total
  } catch (error) {
    uni.showToast({ title: error.message, icon: 'none' })
  } finally {
    loading.value = false
  }
}

function toggle(id) {
  selected.value = selected.value.includes(id)
    ? selected.value.filter(value => value !== id)
    : [...selected.value, id]
}

function removeSelected() {
  if (!selected.value.length) return
  uni.showModal({
    title: '批量删除',
    content: `确认删除已选的 ${selected.value.length} 条观察？`,
    success: async ({ confirm }) => {
      if (!confirm) return
      try {
        const result = await batchDeleteObservations(selected.value)
        selected.value = []
        await load(true)
        uni.showToast({ title: `删除 ${result.successCount} 条`, icon: 'none' })
      } catch (error) {
        uni.showToast({ title: error.message, icon: 'none' })
      }
    }
  })
}

onLoad(() => load(true))
onReachBottom(() => {
  if (items.value.length < total.value) {
    page.value++
    load()
  }
})
</script>

<template>
  <view class="page">
    <view class="row">
      <button @click="uni.navigateTo({ url: '/pages/modules/recognition/observations/create' })">新建观察</button>
      <button class="danger" :disabled="!selected.length" @click="removeSelected">删除已选 {{ selected.length }}</button>
    </view>
    <view class="text muted">共 {{ total }} 条观察，上拉加载更多</view>
    <view v-if="!items.length && !loading" class="card muted">暂无观察记录</view>
    <view v-for="item in items" :key="item.observationId" class="card">
      <view class="row">
        <checkbox :checked="selected.includes(item.observationId)" @click="toggle(item.observationId)" />
        <text @click="uni.navigateTo({ url: `/pages/modules/recognition/observations/detail?observationId=${item.observationId}` })">观察 {{ item.observationId }}</text>
        <text class="tag">{{ item.status }}</text>
      </view>
      <view class="text">物种：{{ item.speciesId || item.provisionalName || '待鉴定' }}</view>
      <view class="text">{{ item.observedAt }} · {{ item.habitat }}</view>
      <view class="row">
        <button class="secondary" @click="uni.navigateTo({ url: `/pages/modules/recognition/observations/edit?observationId=${item.observationId}` })">
          {{ ['DRAFT', 'RETURNED'].includes(item.status) ? '编辑' : '查看' }}
        </button>
        <text class="muted">关联样本 {{ item.sampleIds.length }}</text>
      </view>
    </view>
  </view>
</template>
