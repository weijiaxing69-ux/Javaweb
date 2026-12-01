<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { deleteSample, getSample } from '../../../../services/recognition/samples.js'

const sample = ref(null)

async function load(sampleId) {
  try {
    sample.value = await getSample(sampleId)
  } catch (error) {
    uni.showToast({ title: error.message, icon: 'none' })
  }
}

function remove() {
  uni.showModal({
    title: '删除样本',
    content: '确认删除这个样本？',
    success: async ({ confirm }) => {
      if (!confirm) return
      try {
        await deleteSample(sample.value.sampleId)
        uni.navigateBack()
      } catch (error) {
        uni.showToast({ title: error.message, icon: 'none' })
      }
    }
  })
}

onLoad(options => load(options.sampleId))
</script>

<template>
  <view v-if="sample" class="page">
    <image v-if="sample.mediaType === 'IMAGE'" class="preview" :src="sample.contentUrl" mode="aspectFit" />
    <audio v-else :src="sample.contentUrl" controls />
    <view class="title">样本 {{ sample.sampleId }}</view>
    <view class="text">物种：{{ sample.speciesId || '待鉴定' }}</view>
    <view class="text">审核状态：{{ sample.reviewStatus }}</view>
    <view class="text">可见范围：{{ sample.visibility }}</view>
    <view class="text">采集时间：{{ sample.collectedAt || '未填写' }}</view>
    <view class="row">
      <button @click="uni.navigateTo({ url: `/pages/modules/recognition/samples/edit?sampleId=${sample.sampleId}` })">编辑</button>
      <button class="danger" @click="remove">删除</button>
    </view>
  </view>
</template>
