<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getQuestion, addMessage, closeQuestion, assignQuestion, listExperts } from '../../api/community'

const route = useRoute()
const questionId = route.params.questionId
const question = ref(null)
const messages = ref([])
const replyText = ref('')
const replyType = ref('REPLY')
const showAssign = ref(false)
const experts = ref([])
const assignExpertId = ref(null)

async function load() {
  const data = await getQuestion(questionId)
  question.value = data
  messages.value = data.messages || []
}

async function send() {
  if (!replyText.value.trim()) return
  try {
    await addMessage(questionId, { messageType: replyType.value, content: replyText.value })
  } catch (e) { return alert(e.message) }
  replyText.value = ''
  load()
}

async function close() {
  const pub = confirm('是否公开此问答？（确定=公开，取消=不公开）')
  try {
    await closeQuestion(questionId, { isPublic: pub })
  } catch (e) { return alert(e.message) }
  load()
}

async function openAssign() {
  experts.value = (await listExperts({ pageSize: 100 })).items
  assignExpertId.value = null
  showAssign.value = true
}

async function doAssign() {
  if (!assignExpertId.value) return alert('请选择专家')
  try {
    await assignQuestion(questionId, { expertProfileId: assignExpertId.value })
  } catch (e) { return alert(e.message) }
  showAssign.value = false
  load()
}

onMounted(load)
</script>

<template>
  <div v-if="question" class="detail">
    <h2>{{ question.title }}</h2>
    <div class="meta"><span class="status">{{ question.status }}</span></div>
    <div class="bg">{{ question.background }}</div>
    <button v-if="question.status==='UNASSIGNED'" class="primary assign-btn" @click="openAssign">分派给专家</button>

    <hr />
    <h3>对话记录</h3>
    <div v-if="messages.length===0" class="empty">暂无消息</div>
    <div v-else class="messages">
      <div v-for="m in messages" :key="m.id" class="msg" :class="[m.messageType.toLowerCase(), { mine: m.mine }]">
        <div class="type">{{ m.mine ? '我' : '对方' }} · {{ m.messageType }}</div>
        <div class="content">{{ m.content }}</div>
      </div>
    </div>

    <div v-if="['PROCESSING','WAITING_SUPPLEMENT'].includes(question.status)" class="reply-box">
      <select v-model="replyType">
        <option value="REPLY">答复</option>
        <option value="SUPPLEMENT">补充材料</option>
        <option value="REQUEST_SUPPLEMENT">要求补充</option>
      </select>
      <textarea v-model="replyText" rows="4" placeholder="输入内容"></textarea>
      <button class="primary" @click="send">发送</button>
    </div>
    <button v-if="['ANSWERED','PROCESSING','WAITING_SUPPLEMENT'].includes(question.status)" @click="close">关闭问题</button>

    <div v-if="showAssign" class="modal">
      <div class="modal-box">
        <h3>分派给专家</h3>
        <select v-model="assignExpertId">
          <option :value="null" disabled>请选择专家</option>
          <option v-for="e in experts" :key="e.id" :value="e.id">{{ e.displayName }}（{{ e.direction }}）</option>
        </select>
        <div class="actions">
          <button @click="showAssign=false">取消</button>
          <button class="primary" @click="doAssign">确认分派</button>
        </div>
      </div>
    </div>
  </div>
  <div v-else class="empty">加载中…</div>
</template>

<style scoped>
.detail { padding: 24px; }
.meta { margin-bottom: 12px; }
.status { color: #b8860b; }
.bg { color: #666; margin-bottom: 16px; }
.messages { display: flex; flex-direction: column; gap: 8px; margin-bottom: 16px; }
.msg { border: 1px solid #eee; border-radius: 6px; padding: 10px; max-width: 82%; }
.msg.mine { align-self: flex-end; background: #e8f5e9; border-color: #c8e6c9; }
.msg.reply { background: #f0f7f1; }
.msg.request_supplement { background: #fff8e1; }
.type { font-size: 12px; color: #888; margin-bottom: 4px; }
.reply-box { display: flex; flex-direction: column; gap: 8px; margin-bottom: 12px; }
select, textarea { padding: 8px; }
button { padding: 8px 16px; cursor: pointer; margin-top: 8px; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
.assign-btn { margin-bottom: 12px; }
.empty { color: #999; padding: 24px; }
.modal { position: fixed; inset: 0; background: rgba(0,0,0,.4); display: flex; align-items: center; justify-content: center; }
.modal-box { background: #fff; padding: 20px; border-radius: 8px; width: 480px; display: flex; flex-direction: column; gap: 10px; }
.modal-box select { padding: 8px; }
.actions { display: flex; justify-content: flex-end; gap: 8px; }
</style>
