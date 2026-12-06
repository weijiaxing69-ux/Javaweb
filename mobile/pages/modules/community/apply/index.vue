<script setup>
import { ref, computed } from 'vue'
import { applyExpert } from '../../../../services/community/index.js'

const direction = ref('')
const biography = ref('')
const fileIdsText = ref('')
const message = ref('')

const fileIds = computed(() =>
  fileIdsText.value.split(',').map(s => s.trim()).filter(Boolean).map(Number).filter(n => n > 0)
)

function submit() {
  if (!direction.value.trim()) { uni.showToast({ title: '请填写专业方向', icon: 'none' }); return }
  applyExpert({ direction: direction.value, biography: biography.value, fileIds: fileIds.value })
    .then(() => {
      message.value = '申请已提交，等待管理员审核'
      direction.value = ''
      biography.value = ''
      fileIdsText.value = ''
    })
    .catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}
</script>

<template>
  <view class="page">
    <view class="banner">
      <text class="banner-title">🧑‍🔬 申请成为专家</text>
      <text class="banner-sub">提交后由系统管理员审核你的专业方向与证明材料。</text>
    </view>

    <view class="card">
      <view class="field">
        <text class="label">专业方向</text>
        <input v-model="direction" placeholder="如：植物分类与鉴定" class="input" />
      </view>
      <view class="field">
        <text class="label">个人简介</text>
        <textarea v-model="biography" placeholder="介绍你的专业背景与研究经历" class="textarea" />
      </view>
      <view class="field">
        <text class="label">证明附件编号（可选，逗号分隔）</text>
        <input v-model="fileIdsText" placeholder="如：101,102" class="input" />
      </view>

      <button class="primary" @click="submit">提交申请</button>
      <text v-if="message" class="message">✅ {{ message }}</text>
    </view>
  </view>
</template>

<style scoped>
.page { padding: 24rpx; background: #f6f8f7; min-height: 100vh; }
.banner { background: linear-gradient(135deg, #2b7a4b, #4caf7d); border-radius: 20rpx; padding: 32rpx 28rpx; margin-bottom: 24rpx; }
.banner-title { color: #fff; font-size: 36rpx; font-weight: 700; display: block; margin-bottom: 12rpx; }
.banner-sub { color: rgba(255,255,255,.85); font-size: 26rpx; display: block; line-height: 1.5; }
.card { background: #fff; border-radius: 20rpx; padding: 28rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); }
.field { margin-bottom: 28rpx; }
.label { font-weight: 600; font-size: 28rpx; color: #333; display: block; margin-bottom: 14rpx; }
.input { background: #f7f8fa; border-radius: 12rpx; padding: 20rpx; font-size: 28rpx; }
.textarea { background: #f7f8fa; border-radius: 12rpx; padding: 20rpx; width: 100%; height: 240rpx; box-sizing: border-box; font-size: 28rpx; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; }
.message { color: #2b7a4b; display: block; margin-top: 20rpx; font-size: 26rpx; text-align: center; }
</style>
