<script setup>
import { ref, onMounted } from 'vue'
import { listVerifications, createVerification } from '../../../../services/community/index.js'

const items = ref([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const showCreate = ref(false)
const form = ref({ observationId: '', identifyTaskId: '', conclusion: 'CONFIRMED', opinion: '', concludedSpeciesId: '' })

const conclusionText = (c) => ({ CONFIRMED: '确认', NEED_MATERIAL: '需补充材料', UNCERTAIN: '暂不能确定' }[c] || c)
const conclusionClass = (c) => ({ CONFIRMED: 'c-confirmed', NEED_MATERIAL: 'c-material', UNCERTAIN: 'c-uncertain' }[c] || '')

async function load() {
  loading.value = true
  try {
    const data = await listVerifications({ page: page.value, pageSize: 10 })
    items.value = data.items
    total.value = data.total
  } catch (e) {
    uni.showToast({ title: e.message, icon: 'none' })
  } finally { loading.value = false }
}

function openCreate() {
  form.value = { observationId: '', identifyTaskId: '', conclusion: 'CONFIRMED', opinion: '', concludedSpeciesId: '' }
  showCreate.value = true
}

function submit() {
  if (!form.value.observationId && !form.value.identifyTaskId) {
    uni.showToast({ title: '请填写观察或识别任务编号（二选一）', icon: 'none' })
    return
  }
  if (!form.value.opinion.trim()) {
    uni.showToast({ title: '请填写判断依据', icon: 'none' })
    return
  }
  createVerification({
    observationId: form.value.observationId || null,
    identifyTaskId: form.value.identifyTaskId || null,
    conclusion: form.value.conclusion,
    opinion: form.value.opinion,
    concludedSpeciesId: form.value.concludedSpeciesId || null
  }).then(() => {
    showCreate.value = false
    uni.showToast({ title: '已出具结论', icon: 'success' })
    load()
  }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

function openDetail(id) {
  uni.navigateTo({ url: `/pages/modules/community/verifications/detail?verificationId=${id}` })
}

function prevPage() { if (page.value > 1) { page.value--; load() } }
function nextPage() { if (page.value * 10 < total.value) { page.value++; load() } }

onMounted(load)
</script>

<template>
  <view class="page">
    <view class="toolbar">
      <button class="primary" size="mini" @click="openCreate">出具复核结论</button>
    </view>

    <view v-if="loading" class="empty">加载中…</view>
    <view v-else-if="items.length === 0" class="empty">暂无复核记录</view>
    <view v-else class="list">
      <view v-for="v in items" :key="v.id" class="card" @click="openDetail(v.id)">
        <view class="head">
          <text class="badge" :class="conclusionClass(v.conclusion)">{{ conclusionText(v.conclusion) }}</text>
          <text class="id">复核 #{{ v.id }}</text>
        </view>
        <text class="obj">观察 #{{ v.observationId || '—' }} / 识别 #{{ v.identifyTaskId || '—' }}</text>
        <text class="opinion">{{ v.opinion }}</text>
      </view>
    </view>

    <view class="pager">
      <button size="mini" :disabled="page<=1" @click="prevPage">上一页</button>
      <text class="pg">{{ page }} / {{ Math.max(1, Math.ceil(total/10)) }}</text>
      <button size="mini" :disabled="page*10>=total" @click="nextPage">下一页</button>
    </view>

    <view v-if="showCreate" class="mask" @click="showCreate=false">
      <view class="sheet" @click.stop>
        <text class="sheet-title">出具专业复核结论</text>

        <text class="label">观察编号 / 识别任务编号（二选一）</text>
        <input class="input" v-model="form.observationId" placeholder="observationId" />
        <input class="input" v-model="form.identifyTaskId" placeholder="identifyTaskId" />

        <text class="label">结论</text>
        <picker :range="['确认','需补充材料','暂不能确定']" @change="(e)=>{form.conclusion=['CONFIRMED','NEED_MATERIAL','UNCERTAIN'][Number(e.detail.value)]}">
          <view class="field">{{ conclusionText(form.conclusion) }}</view>
        </picker>

        <text class="label">确定物种编号（可选）</text>
        <input class="input" v-model="form.concludedSpeciesId" placeholder="concludedSpeciesId" />

        <text class="label">判断依据与意见</text>
        <textarea class="textarea" v-model="form.opinion" placeholder="判断依据" />

        <view class="sheet-ops">
          <button size="mini" class="cancel" @click="showCreate=false">取消</button>
          <button size="mini" class="primary" @click="submit">提交</button>
        </view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.page { padding: 20rpx; }
.toolbar { display: flex; justify-content: flex-end; margin-bottom: 20rpx; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; padding: 0 24rpx; }
.list { display: flex; flex-direction: column; gap: 20rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 24rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); }
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.badge { font-size: 22rpx; padding: 4rpx 14rpx; border-radius: 999rpx; }
.c-confirmed { background: #e8f5e9; color: #2b7a4b; }
.c-material { background: #fff3e0; color: #e67e22; }
.c-uncertain { background: #eceff1; color: #607d8b; }
.id { font-size: 24rpx; color: #999; }
.obj { font-size: 26rpx; color: #888; display: block; margin-bottom: 8rpx; }
.opinion { font-size: 28rpx; color: #555; display: block; line-height: 1.6; }
.empty { color: #999; padding: 100rpx; text-align: center; }
.pager { display: flex; align-items: center; justify-content: center; gap: 20rpx; margin-top: 24rpx; }
.pg { font-size: 26rpx; color: #666; }
.mask { position: fixed; inset: 0; background: rgba(0,0,0,.45); z-index: 99; display: flex; align-items: flex-end; }
.sheet { background: #fff; width: 100%; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 32rpx 48rpx; max-height: 85vh; overflow-y: auto; }
.sheet-title { font-size: 34rpx; font-weight: 600; color: #222; display: block; margin-bottom: 8rpx; text-align: center; }
.label { font-size: 26rpx; color: #888; display: block; margin: 20rpx 0 10rpx; }
.field { padding: 20rpx; background: #f7f8fa; border-radius: 12rpx; font-size: 28rpx; color: #333; }
.input, .textarea { width: 100%; box-sizing: border-box; padding: 20rpx; background: #f7f8fa; border-radius: 12rpx; font-size: 28rpx; margin-bottom: 12rpx; }
.textarea { height: 160rpx; }
.sheet-ops { display: flex; gap: 20rpx; margin-top: 32rpx; }
.sheet-ops button { flex: 1; }
.cancel { background: #f5f5f5; color: #666; }
</style>
