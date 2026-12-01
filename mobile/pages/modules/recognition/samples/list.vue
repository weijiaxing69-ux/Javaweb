<script setup>
import { ref } from 'vue'
import { onLoad, onReachBottom } from '@dcloudio/uni-app'
import { batchDeleteSamples, listSamples } from '../../../../services/recognition/samples.js'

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
    const data = await listSamples({ page: page.value, pageSize })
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

async function removeSelected() {
  if (!selected.value.length) return
  uni.showModal({
    title: '批量删除',
    content: `确认删除已选的 ${selected.value.length} 个样本？`,
    success: async ({ confirm }) => {
      if (!confirm) return
      try {
        const result = await batchDeleteSamples(selected.value)
        selected.value = []
        await load(true)
        uni.showToast({ title: `删除 ${result.successCount} 个`, icon: 'none' })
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
      <button @click="uni.navigateTo({ url: '/pages/modules/recognition/samples/create' })">上传新建</button>
      <button class="danger" :disabled="!selected.length" @click="removeSelected">删除已选 {{ selected.length }}</button>
    </view>
    <view class="text muted">共 {{ total }} 个样本，上拉加载更多</view>
    <view v-if="!items.length && !loading" class="card muted">暂无样本</view>
    <view v-for="item in items" :key="item.sampleId" class="card">
      <view class="row">
        <checkbox :checked="selected.includes(item.sampleId)" @click="toggle(item.sampleId)" />
        <text @click="uni.navigateTo({ url: `/pages/modules/recognition/samples/detail?sampleId=${item.sampleId}` })">样本 {{ item.sampleId }}</text>
        <text class="tag">{{ item.mediaType === 'IMAGE' ? '图片' : '音频' }}</text>
      </view>
      <view class="text">物种：{{ item.speciesId || '待鉴定' }}</view>
      <view class="text">审核：{{ item.reviewStatus }} · {{ item.visibility }}</view>
      <view class="row">
        <button class="secondary" @click="uni.navigateTo({ url: `/pages/modules/recognition/samples/edit?sampleId=${item.sampleId}` })">编辑</button>
        <text class="muted">{{ item.collectedAt || '未填写采集时间' }}</text>
      </view>
    </view>
  </view>
</template>
