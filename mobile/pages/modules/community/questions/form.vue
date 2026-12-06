<script setup>
import { ref } from 'vue'
import { createQuestion } from '../../../../services/community/index.js'

const title = ref('')
const background = ref('')
const submitting = ref(false)

function submit() {
  if (!title.value.trim()) { uni.showToast({ title: '请填写标题', icon: 'none' }); return }
  if (!background.value.trim()) { uni.showToast({ title: '请填写背景', icon: 'none' }); return }
  submitting.value = true
  createQuestion({ title: title.value, background: background.value })
    .then(() => {
      uni.showToast({ title: '已提交', icon: 'success' })
      setTimeout(() => uni.navigateBack(), 800)
    })
    .catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    .finally(() => { submitting.value = false })
}
</script>

<template>
  <view class="page">
    <view class="card">
      <view class="field">
        <text class="label">标题</text>
        <input v-model="title" placeholder="简明扼要地描述你的问题" class="input" />
      </view>
      <view class="field">
        <text class="label">背景描述</text>
        <textarea v-model="background" placeholder="详细描述你的问题背景、已尝试的方法等…" class="textarea" />
      </view>
      <button class="primary" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '提交问题' }}</button>
    </view>
  </view>
</template>

<style scoped>
.page { padding: 24rpx; background: #f6f8f7; min-height: 100vh; }
.card { background: #fff; border-radius: 20rpx; padding: 28rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); }
.field { margin-bottom: 28rpx; }
.label { font-weight: 600; font-size: 28rpx; color: #333; display: block; margin-bottom: 14rpx; }
.input { background: #f7f8fa; border-radius: 12rpx; padding: 20rpx; font-size: 28rpx; }
.textarea { background: #f7f8fa; border-radius: 12rpx; padding: 20rpx; width: 100%; height: 360rpx; box-sizing: border-box; font-size: 28rpx; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; }
.primary[disabled] { opacity: 0.5; }
</style>
