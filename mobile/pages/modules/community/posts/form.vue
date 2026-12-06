<script setup>
import { ref } from 'vue'
import { createPost } from '../../../../services/community/index.js'

const category = ref('NOTE')
const categoryIndex = ref(0)
const title = ref('')
const body = ref('')
const submitting = ref(false)

const catList = ['观察笔记', '科普分享', '求鉴定']
const catMap = ['NOTE', 'SCIENCE', 'IDENTIFICATION']

function onCategory(e) {
  categoryIndex.value = Number(e.detail.value)
  category.value = catMap[categoryIndex.value]
}

function submit() {
  if (!title.value.trim()) { uni.showToast({ title: '请填写标题', icon: 'none' }); return }
  if (!body.value.trim()) { uni.showToast({ title: '请填写正文', icon: 'none' }); return }
  submitting.value = true
  createPost({ category: category.value, title: title.value, body: body.value })
    .then(data => {
      uni.showToast({ title: '已保存草稿', icon: 'success' })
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
        <text class="label">分类</text>
        <picker :range="catList" :value="categoryIndex" @change="onCategory">
          <view class="picker">{{ catList[categoryIndex] }} ▾</view>
        </picker>
      </view>
      <view class="field">
        <text class="label">标题</text>
        <input v-model="title" placeholder="给帖子起个标题" class="input" />
      </view>
      <view class="field">
        <text class="label">正文</text>
        <textarea v-model="body" placeholder="分享你的观察、知识与见闻…" class="textarea" :maxlength="-1" />
      </view>
      <button class="primary" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '保存草稿' }}</button>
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
.picker { background: #f7f8fa; border-radius: 12rpx; padding: 20rpx; font-size: 28rpx; color: #333; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; }
.primary[disabled] { opacity: 0.5; }
</style>
