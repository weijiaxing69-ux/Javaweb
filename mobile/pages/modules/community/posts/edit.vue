<script setup>
import { ref, onMounted } from 'vue'
import { getPost, updatePost } from '../../../../services/community/index.js'

const postId = ref('')
const form = ref({ title: '', body: '' })
const submitting = ref(false)

function load() {
  getPost(postId.value).then(p => {
    form.value = { title: p.title || '', body: p.body || '' }
  }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

function submit() {
  if (!form.value.title.trim()) { uni.showToast({ title: '请填写标题', icon: 'none' }); return }
  if (!form.value.body.trim()) { uni.showToast({ title: '请填写正文', icon: 'none' }); return }
  submitting.value = true
  updatePost(postId.value, form.value)
    .then(() => {
      uni.showToast({ title: '已保存为新版本', icon: 'success' })
      setTimeout(() => uni.navigateBack(), 800)
    })
    .catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    .finally(() => { submitting.value = false })
}

onMounted(() => {
  const pages = getCurrentPages()
  const cur = pages[pages.length - 1]
  postId.value = (cur.$page && cur.$page.options && cur.$page.options.postId) || cur.options?.postId || ''
  load()
})
</script>

<template>
  <view class="page">
    <view class="card">
      <view class="hint">修改公开帖子会生成新版本，需重新审核后才公开。</view>
      <view class="field">
        <text class="label">标题</text>
        <input v-model="form.title" placeholder="标题" class="input" />
      </view>
      <view class="field">
        <text class="label">正文</text>
        <textarea v-model="form.body" placeholder="正文内容" class="textarea" :maxlength="-1" />
      </view>
      <button class="primary" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '保存为新版本' }}</button>
    </view>
  </view>
</template>

<style scoped>
.page { padding: 24rpx; background: #f6f8f7; min-height: 100vh; }
.card { background: #fff; border-radius: 20rpx; padding: 28rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); }
.hint { color: #e67e22; font-size: 26rpx; background: #fff3e0; padding: 16rpx 20rpx; border-radius: 12rpx; margin-bottom: 24rpx; line-height: 1.5; }
.field { margin-bottom: 28rpx; }
.label { font-weight: 600; font-size: 28rpx; color: #333; display: block; margin-bottom: 14rpx; }
.input { background: #f7f8fa; border-radius: 12rpx; padding: 20rpx; font-size: 28rpx; }
.textarea { background: #f7f8fa; border-radius: 12rpx; padding: 20rpx; width: 100%; height: 360rpx; box-sizing: border-box; font-size: 28rpx; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; }
.primary[disabled] { opacity: 0.5; }
</style>
