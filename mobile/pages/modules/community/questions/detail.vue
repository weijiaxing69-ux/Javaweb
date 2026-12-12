<script setup>
import { ref, onMounted } from 'vue'
import { getQuestion, addMessage, closeQuestion, assignQuestion, listExperts } from '../../../../services/community/index.js'

const questionId = ref('')
const question = ref(null)
const messages = ref([])
const replyText = ref('')
const replyType = ref('REPLY')
const replyIndex = ref(0)
const showAssign = ref(false)
const experts = ref([])
const expertNames = ref([])
const expertIndex = ref(0)

const replyTypeList = ['答复', '补充材料', '要求补充']
const replyTypeMap = ['REPLY', 'SUPPLEMENT', 'REQUEST_SUPPLEMENT']

const statusText = (s) => ({ UNASSIGNED: '待分派', PENDING_ACCEPT: '待接收', PROCESSING: '处理中', WAITING_SUPPLEMENT: '待补充', ANSWERED: '已答复', CLOSED: '已关闭' }[s] || s)
const msgTypeText = (t) => ({ REPLY: '答复', SUPPLEMENT: '补充材料', REQUEST_SUPPLEMENT: '要求补充' }[t] || t)

function load() {
  getQuestion(questionId.value).then(data => {
    question.value = data
    messages.value = data.messages || []
  }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

function onReplyType(e) {
  replyIndex.value = Number(e.detail.value)
  replyType.value = replyTypeMap[replyIndex.value]
}

function send() {
  if (!replyText.value.trim()) return
  addMessage(questionId.value, { messageType: replyType.value, content: replyText.value })
    .then(() => { replyText.value = ''; load() })
    .catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

function close() {
  uni.showModal({
    title: '关闭问题',
    content: '是否公开此问答？',
    confirmText: '公开并关闭',
    cancelText: '不公开关闭',
    success: (r) => {
      closeQuestion(questionId.value, { isPublic: r.confirm }).then(() => load())
        .catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

function openAssign() {
  expertIndex.value = 0
  showAssign.value = true
  listExperts({ pageSize: 100 }).then(data => {
    experts.value = data.items
    expertNames.value = data.items.map(e => (e.displayName || '专家') + ' · ' + e.direction)
  }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

function onPickExpert(e) {
  expertIndex.value = Number(e.detail.value)
}

function doAssign() {
  const expert = experts.value[expertIndex.value]
  if (!expert) { uni.showToast({ title: '请选择专家', icon: 'none' }); return }
  assignQuestion(questionId.value, { expertProfileId: expert.id }).then(() => {
    showAssign.value = false
    uni.showToast({ title: '已分派', icon: 'success' })
    load()
  }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

onMounted(() => {
  const pages = getCurrentPages()
  const cur = pages[pages.length - 1]
  questionId.value = (cur.$page && cur.$page.options && cur.$page.options.questionId) || cur.options?.questionId || ''
  load()
})
</script>

<template>
  <view v-if="question" class="page">
    <view class="card">
      <view class="head">
        <text class="title">{{ question.title }}</text>
        <text class="badge">{{ statusText(question.status) }}</text>
      </view>
      <text class="bg">{{ question.background }}</text>
      <button v-if="question.status==='UNASSIGNED'" size="mini" class="assign-btn" @click="openAssign">分派给专家</button>
    </view>

    <view class="card">
      <text class="section">对话记录 {{ messages.length }}</text>
      <view v-if="messages.length===0" class="empty">暂无消息</view>
      <view v-else class="messages">
        <view v-for="m in messages" :key="m.id" class="msg" :class="[m.messageType.toLowerCase(), { mine: m.mine }]">
          <text class="type">{{ (m.mine ? '我 · ' : '') + msgTypeText(m.messageType) }}</text>
          <text class="content">{{ m.content }}</text>
        </view>
      </view>

      <view v-if="['PROCESSING','WAITING_SUPPLEMENT'].includes(question.status)" class="reply-box">
        <picker :range="replyTypeList" :value="replyIndex" @change="onReplyType">
          <view class="picker">{{ replyTypeList[replyIndex] }} ▾</view>
        </picker>
        <textarea v-model="replyText" class="textarea" placeholder="输入内容" />
        <button size="mini" class="primary" @click="send">发送</button>
      </view>
      <button v-if="['ANSWERED','PROCESSING','WAITING_SUPPLEMENT'].includes(question.status)" size="mini" class="close-btn" @click="close">关闭问题</button>
    </view>

    <view v-if="showAssign" class="mask" @click="showAssign=false">
      <view class="sheet" @click.stop>
        <text class="sheet-title">分派给专家</text>
        <picker :range="expertNames" :value="expertIndex" @change="onPickExpert">
          <view class="field">{{ expertNames.length ? expertNames[expertIndex] : '加载专家中…' }}</view>
        </picker>
        <view class="sheet-ops">
          <button size="mini" class="cancel" @click="showAssign=false">取消</button>
          <button size="mini" class="primary" @click="doAssign">确认分派</button>
        </view>
      </view>
    </view>
  </view>
  <view v-else class="empty">加载中…</view>
</template>

<style scoped>
.page { padding: 24rpx; background: #f6f8f7; min-height: 100vh; }
.card { background: #fff; border-radius: 20rpx; padding: 28rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); margin-bottom: 24rpx; }
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16rpx; margin-bottom: 16rpx; }
.title { font-size: 36rpx; font-weight: 700; color: #222; flex: 1; line-height: 1.4; }
.badge { font-size: 24rpx; color: #e67e22; background: #fff3e0; padding: 4rpx 16rpx; border-radius: 999rpx; flex-shrink: 0; }
.bg { color: #555; font-size: 28rpx; display: block; line-height: 1.7; }
.assign-btn { margin-top: 16rpx; background: #e3f2fd; color: #1976d2; border-radius: 999rpx; }
.section { font-weight: 600; font-size: 30rpx; color: #222; display: block; margin-bottom: 16rpx; }
.messages { display: flex; flex-direction: column; gap: 12rpx; margin-bottom: 20rpx; }
.msg { border-radius: 12rpx; padding: 20rpx; max-width: 82%; }
.msg.mine { align-self: flex-end; background: #e8f5e9; }
.msg.reply { background: #f0f7f1; }
.msg.supplement { background: #f0f4fb; }
.msg.request_supplement { background: #fff8e1; }
.type { font-size: 22rpx; color: #999; display: block; margin-bottom: 8rpx; }
.content { font-size: 28rpx; color: #333; line-height: 1.6; }
.reply-box { display: flex; flex-direction: column; gap: 12rpx; margin-bottom: 20rpx; }
.picker { background: #f7f8fa; border-radius: 12rpx; padding: 16rpx; font-size: 28rpx; color: #333; }
.textarea { background: #f7f8fa; border-radius: 12rpx; padding: 16rpx; height: 160rpx; width: 100%; box-sizing: border-box; font-size: 28rpx; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; }
.close-btn { background: #f5f5f5; color: #666; border-radius: 999rpx; }
.mask { position: fixed; inset: 0; background: rgba(0,0,0,.45); z-index: 99; display: flex; align-items: flex-end; }
.sheet { background: #fff; width: 100%; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 32rpx 48rpx; }
.sheet-title { font-size: 34rpx; font-weight: 600; color: #222; display: block; margin-bottom: 24rpx; text-align: center; }
.field { padding: 20rpx; background: #f7f8fa; border-radius: 12rpx; font-size: 28rpx; color: #333; }
.sheet-ops { display: flex; gap: 20rpx; margin-top: 32rpx; }
.sheet-ops button { flex: 1; }
.cancel { background: #f5f5f5; color: #666; }
.empty { color: #999; padding: 40rpx; text-align: center; font-size: 26rpx; }
</style>
