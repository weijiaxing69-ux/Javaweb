<script setup>
import { computed, reactive, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { knowledge } from '../../../services/knowledge/index.js'

// 移动端文章维护：作者可新建/编辑自己的文章，管理员可直接设置发布状态。
const id = ref('')
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const session = ref(null)
const statuses = ['DRAFT', 'PENDING', 'PUBLISHED', 'RETURNED', 'OFFLINE']
const statusLabels = ['草稿', '待审核', '已发布', '已退回', '已下线']
const form = reactive({ title: '', body: '', source: '', status: 'DRAFT' })

const isAdmin = computed(() => Boolean(session.value?.admin))
const statusIndex = computed(() => Math.max(0, statuses.indexOf(form.status)))

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [currentSession, current] = await Promise.all([
      knowledge('/session'),
      id.value ? knowledge(`/articles/${id.value}`) : Promise.resolve(null)
    ])
    session.value = currentSession
    if (current) {
      if (!current.canEdit) throw new Error('无权编辑该文章')
      Object.assign(form, {
        title: current.title,
        body: current.body,
        source: current.source,
        status: current.status
      })
    }
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

function pickStatus(event) {
  form.status = statuses[Number(event.detail.value)] || 'DRAFT'
}

async function save() {
  saving.value = true
  error.value = ''
  try {
    const body = { title: form.title, body: form.body, source: form.source }
    if (isAdmin.value) body.status = form.status
    if (id.value) await knowledge(`/articles/${id.value}`, 'PATCH', body)
    else await knowledge('/articles', 'POST', body)
    uni.showToast({ title: '已保存', icon: 'success' })
    uni.navigateBack()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

onLoad(options => {
  id.value = options?.id || ''
  load()
})
</script>

<template>
  <view class="page">
    <view class="title">{{ id ? '编辑科普文章' : '写科普文章' }}</view>
    <view v-if="error" class="error">{{ error }}</view>
    <view v-if="loading" class="hint">正在读取文章…</view>

    <view v-else class="panel">
      <view class="label">标题</view>
      <input v-model="form.title" maxlength="200" placeholder="文章标题" />

      <template v-if="isAdmin">
        <view class="label">文章状态</view>
        <picker mode="selector" :range="statusLabels" :value="statusIndex" @change="pickStatus">
          <view class="picker">{{ statusLabels[statusIndex] }}</view>
        </picker>
      </template>
      <view v-else class="hint">保存后为草稿；已发布文章被修改后会重新进入待审核。</view>

      <view class="label">正文</view>
      <textarea v-model="form.body" maxlength="20000" placeholder="文章正文" />

      <view class="label">资料来源</view>
      <textarea v-model="form.source" maxlength="20000" placeholder="来源、作者与许可" />

      <button class="action" :disabled="saving" @tap="save">{{ saving ? '保存中…' : '保存文章' }}</button>
    </view>
  </view>
</template>

<style scoped>
.page{padding:28rpx}
.title{font-size:40rpx;font-weight:700;margin-bottom:24rpx}
.panel{padding:24rpx;background:white;border:1rpx solid #d4e1d7;border-radius:14rpx;margin:20rpx 0}
.label{font-size:26rpx;color:#5e7466;margin:18rpx 0 8rpx}
.picker,input,textarea{background:#f7faf7;border:1rpx solid #c6d6ca;border-radius:10rpx;padding:18rpx;font-size:27rpx;width:100%;box-sizing:border-box}
textarea{min-height:260rpx}
.action{margin-top:24rpx;font-size:28rpx}
.hint{font-size:25rpx;color:#617867;line-height:1.7;margin:10rpx 0}
.error{color:#8b3028;background:#f9e9e4;padding:16rpx;border-radius:8rpx;margin:12rpx 0}
</style>
