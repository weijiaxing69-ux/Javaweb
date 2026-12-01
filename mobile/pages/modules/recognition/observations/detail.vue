<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { deleteObservation, getObservation, submitObservation } from '../../../../services/recognition/observations.js'

const observation = ref(null)
const busy = ref(false)

async function load(id) {
  try {
    observation.value = await getObservation(id)
  } catch (error) {
    uni.showToast({ title: error.message, icon: 'none' })
  }
}

function submit() {
  uni.showModal({
    title: '提交观察',
    content: '提交后普通编辑将被锁定。',
    success: async ({ confirm }) => {
      if (!confirm) return
      busy.value = true
      try {
        observation.value = await submitObservation(observation.value.observationId)
        uni.showToast({ title: '已提交', icon: 'success' })
      } catch (error) {
        uni.showToast({ title: error.message, icon: 'none' })
      } finally {
        busy.value = false
      }
    }
  })
}

function remove() {
  uni.showModal({
    title: '删除观察',
    content: '确认删除这条草稿？',
    success: async ({ confirm }) => {
      if (!confirm) return
      try {
        await deleteObservation(observation.value.observationId)
        uni.navigateBack()
      } catch (error) {
        uni.showToast({ title: error.message, icon: 'none' })
      }
    }
  })
}

onLoad(options => load(options.observationId))
</script>

<template>
  <view v-if="observation" class="page">
    <view class="title">观察 {{ observation.observationId }}</view>
    <view class="text"><text class="tag">{{ observation.status }}</text> · {{ observation.visibility }}</view>
    <view class="card">
      <view class="text">物种：{{ observation.speciesId || observation.provisionalName || '待鉴定' }}</view>
      <view class="text">时间：{{ observation.observedAt }}</view>
      <view class="text">生境：{{ observation.habitat }}</view>
      <view class="text">数量：{{ observation.quantity ?? '未知' }}</view>
      <view class="text">说明：{{ observation.description || '未填写' }}</view>
      <view class="text">位置：{{ observation.longitude ?? '未记录' }} {{ observation.latitude ?? '' }}（{{ observation.locationSource }}）</view>
      <view class="text">关联样本：{{ observation.sampleIds.join('、') || '无' }}</view>
    </view>
    <view v-if="['DRAFT', 'RETURNED'].includes(observation.status)" class="row">
      <button :disabled="busy" @click="submit">{{ busy ? '提交中…' : '提交观察' }}</button>
      <button class="danger" @click="remove">删除草稿</button>
    </view>
  </view>
</template>
