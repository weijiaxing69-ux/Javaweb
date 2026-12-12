<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  getQuestion, addMessage, closeQuestion, assignQuestion, listExperts,
  reopenQuestion, approveReopen, rejectReopen, decidePublic as setPublic
} from '../../api/community'
import { authState } from '../../state/auth.js'
import { isAdmin } from '../../config/navigation.js'
import BackLink from '../../components/common/BackLink.vue'

const STATUS = {
  UNASSIGNED: '待分配', PENDING_ACCEPT: '待接收', PROCESSING: '处理中',
  WAITING_SUPPLEMENT: '待补充', ANSWERED: '已答复', CLOSED: '已关闭'
}
const MESSAGE = {
  REPLY: '专家答复', SUPPLEMENT: '提问人补充', REQUEST_SUPPLEMENT: '要求补充材料'
}

const route = useRoute()
const router = useRouter()
const questionId = route.params.questionId
const question = ref(null)
const messages = ref([])
const loading = ref(true)
const error = ref('')
const notice = ref('')

const content = ref('')
const messageType = ref('REPLY')
const sending = ref(false)

const showAssign = ref(false)
const experts = ref([])
const assignExpertId = ref('')

const admin = computed(() => isAdmin(authState.user))
const canAssign = computed(() => admin.value && question.value?.status === 'UNASSIGNED')
const composerType = computed(() => {
  if (question.value?.canReply) return 'REPLY'
  if (question.value?.mine) return 'SUPPLEMENT'
  return null
})
// 已答复状态仍可继续对话：专家补充、提问人追问，直到关闭。
const canCompose = computed(() => Boolean(composerType.value) && ['PROCESSING', 'WAITING_SUPPLEMENT', 'ANSWERED'].includes(question.value?.status))
const canClose = computed(() => ['ANSWERED', 'PROCESSING', 'WAITING_SUPPLEMENT'].includes(question.value?.status)
  && (question.value?.mine || question.value?.canReply || admin.value))

const acceptance = computed(() => {
  const status = question.value?.status
  if (status === 'PENDING_ACCEPT') return '专家尚未接受'
  if (['PROCESSING', 'WAITING_SUPPLEMENT', 'ANSWERED', 'CLOSED'].includes(status)) return '专家已接受'
  return null
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await getQuestion(questionId)
    question.value = data
    messages.value = data.messages ?? []
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

async function send() {
  if (!content.value.trim() || sending.value) return
  sending.value = true
  error.value = ''
  try {
    await addMessage(questionId, { messageType: messageType.value, content: content.value.trim() })
    content.value = ''
    notice.value = '已发送'
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    sending.value = false
  }
}

async function closeQuestionAction() {
  // 提问人和管理员可以在关闭时决定是否公开，专家关闭时不公开。
  const canChoosePublic = admin.value || question.value?.mine
  const publish = canChoosePublic
    ? confirm('关闭问题后是否对其他用户公开？\n确定 = 公开，取消 = 仅参与者可见')
    : false
  error.value = ''
  try {
    await closeQuestion(questionId, { isPublic: publish })
    notice.value = '问题已关闭'
    await load()
  } catch (exception) {
    error.value = exception.message
  }
}

// —— 关闭后的处理：直接重开 / 申请重开 / 申请公开 ——
const requestKind = ref(null)          // reopen | public | rejectReopen
const requestText = ref('')
const acting = ref(false)

async function directReopen() {
  if (!confirm('重新打开这个问题？对话会恢复可发言。')) return
  acting.value = true
  error.value = ''
  try {
    await reopenQuestion(questionId)
    notice.value = '问题已重新打开'
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    acting.value = false
  }
}

function openRequest(kind) {
  requestKind.value = kind
  requestText.value = ''
  error.value = ''
}

async function submitRequest() {
  if (!requestKind.value) return
  if (!requestText.value.trim()) { error.value = '请填写理由'; return }
  acting.value = true
  error.value = ''
  try {
    if (requestKind.value === 'reopen') {
      await reopenQuestion(questionId, { reason: requestText.value.trim() })
      notice.value = '重开申请已提交，等待关闭人处理'
    } else {
      await rejectReopen(questionId, { reason: requestText.value.trim() })
      notice.value = '已驳回重开申请'
    }
    requestKind.value = null
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    acting.value = false
  }
}

async function approveRequest() {
  acting.value = true
  error.value = ''
  try {
    await approveReopen(questionId)
    notice.value = '已同意重新打开'
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    acting.value = false
  }
}

async function decidePublic(isPublic) {
  acting.value = true
  error.value = ''
  try {
    await setPublic(questionId, { isPublic })
    notice.value = isPublic ? '问题已公开' : '已取消公开'
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    acting.value = false
  }
}

async function openAssign() {
  try {
    experts.value = (await listExperts({ pageSize: 100 })).items ?? []
  } catch {
    experts.value = []
  }
  assignExpertId.value = experts.value[0]?.id ?? ''
  showAssign.value = true
}

async function doAssign() {
  if (!assignExpertId.value) { error.value = '请选择专家'; return }
  error.value = ''
  try {
    await assignQuestion(questionId, { expertProfileId: assignExpertId.value })
    showAssign.value = false
    notice.value = '已分派给专家，等待接收'
    await load()
  } catch (exception) {
    error.value = exception.message
  }
}

onMounted(load)
</script>

<template>
  <div class="page-narrow">
    <BackLink to="/community/expert-questions" label="返回问题列表" />

    <p v-if="loading" class="wb-loading">正在读取问题…</p>

    <template v-if="question">
      <header class="page-head">
        <p class="eyebrow">QUESTION #{{ question.id }}</p>
        <h1>{{ question.title }}</h1>
        <div class="post-meta">
          <span class="tag" :class="{ 'tag-off': ['UNASSIGNED', 'CLOSED'].includes(question.status) }">{{ STATUS[question.status] ?? question.status }}</span>
          <span v-if="question.expertName">受理专家：{{ question.expertName }}<template v-if="question.expertDirection">（{{ question.expertDirection }}）</template></span>
          <span v-else-if="question.assignedExpertId">受理专家：专家 #{{ question.assignedExpertId }}</span>
          <span v-if="acceptance && question.involved" class="tag">{{ acceptance }}</span>
          <span v-if="question.isPublic" class="tag">已公开</span>
        </div>
      </header>

      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-if="notice" class="success" role="status">{{ notice }}</p>

      <article class="panel post-body">{{ question.background || '（提问人未填写背景）' }}</article>

      <div class="row-links">
        <button v-if="canAssign" type="button" class="link-btn" @click="openAssign">分派给专家</button>
        <button v-if="canClose" type="button" class="link-btn" @click="closeQuestionAction">关闭问题</button>
      </div>

      <section v-if="question.status === 'CLOSED'" class="panel closed-panel">
        <!-- 无关人员只看公开状态和受理专家，不展示内部流转与操作。 -->
        <p v-if="!question.involved" class="closed-lead">
          该问答已公开，受理专家：{{ question.expertName || '未指派' }}<template v-if="question.expertDirection">（{{ question.expertDirection }}）</template>。
        </p>
        <template v-else>
          <p class="closed-lead">
            <strong>该问题已关闭</strong>。
            {{ question.selfClosed ? '由你关闭，可以直接重新打开。' : '由专家或管理员关闭，如需继续对话请提交申请。' }}
          </p>
          <p v-if="question.isPublic" class="form-hint">已公开：所有用户都能查看本问答。</p>
          <p v-if="question.reopenRequested" class="closed-note">重开申请：{{ question.reopenNote || '（未填写理由）' }}</p>
        </template>
        <div v-if="question.involved" class="row-links">
          <button v-if="question.canReopen" type="button" class="link-btn" :disabled="acting" @click="directReopen">重新打开</button>
          <button v-if="question.canRequestReopen" type="button" class="link-btn" :disabled="acting" @click="openRequest('reopen')">申请重新打开</button>
          <template v-if="question.canDecideReopen">
            <button type="button" class="link-btn" :disabled="acting" @click="approveRequest">同意重开</button>
            <button type="button" class="link-btn danger" :disabled="acting" @click="openRequest('rejectReopen')">驳回申请</button>
          </template>
          <button v-if="question.canSetPublic && !question.isPublic" type="button" class="link-btn" :disabled="acting" @click="decidePublic(true)">公开给其他人看</button>
          <button v-if="question.canSetPublic && question.isPublic" type="button" class="link-btn danger" :disabled="acting" @click="decidePublic(false)">取消公开</button>
        </div>
      </section>

      <section class="panel">
        <header class="panel-head"><h2>对话记录</h2><span>{{ messages.length }} 条</span></header>
        <ul class="message-list">
          <li v-for="message in messages" :key="message.id" class="message" :class="{ mine: message.mine }">
            <div class="message-meta">
              <strong>{{ message.authorName || (message.mine ? '我' : '对方') }}</strong>
              <span class="tag">{{ MESSAGE[message.messageType] ?? message.messageType }}</span>
            </div>
            <p>{{ message.content }}</p>
          </li>
          <li v-if="!messages.length" class="panel-empty">暂无对话</li>
        </ul>
      </section>

      <form v-if="canCompose" class="form-card" @submit.prevent="send">
        <h2>{{ composerType === 'REPLY' ? '提交答复' : '补充材料' }}</h2>
        <label v-if="question.canReply">
          <span>消息类型</span>
          <select v-model="messageType">
            <option value="REPLY">专家答复</option>
            <option value="REQUEST_SUPPLEMENT">要求补充材料</option>
          </select>
        </label>
        <label>
          <span>内容</span>
          <textarea v-model="content" rows="5" maxlength="5000" placeholder="输入回复内容" />
        </label>
        <div class="row-links">
          <button type="submit" :disabled="sending || !content.trim()">{{ sending ? '发送中…' : '发送' }}</button>
        </div>
      </form>

      <div v-if="requestKind" class="modal-mask" @click.self="requestKind = null">
        <form class="modal-card" @submit.prevent="submitRequest">
          <h2>{{ requestKind === 'reopen' ? '申请重新打开' : '驳回重开申请' }}</h2>
          <label>
            <span>{{ requestKind === 'rejectReopen' ? '驳回理由' : '理由' }}</span>
            <textarea v-model="requestText" rows="4" maxlength="1000" placeholder="说明需要继续处理的原因" />
          </label>
          <div class="row-links">
            <button type="submit" :disabled="acting || !requestText.trim()">{{ acting ? '提交中…' : '提交' }}</button>
            <button type="button" class="link-btn" @click="requestKind = null">取消</button>
          </div>
        </form>
      </div>

      <div v-if="showAssign" class="modal-mask" @click.self="showAssign = false">
        <form class="modal-card" @submit.prevent="doAssign">
          <h2>分派给专家</h2>
          <label>
            <span>受理专家</span>
            <select v-model="assignExpertId">
              <option v-if="!experts.length" value="">暂无认证专家</option>
              <option v-for="expert in experts" :key="expert.id" :value="expert.id">{{ expert.displayName }}（{{ expert.direction }}）</option>
            </select>
          </label>
          <div class="row-links">
            <button type="submit" :disabled="!assignExpertId">确认分派</button>
            <button type="button" class="link-btn" @click="showAssign = false">取消</button>
          </div>
        </form>
      </div>
    </template>

    <p v-else-if="!loading" class="error" role="alert">{{ error || '问题不存在或无权查看' }}</p>
  </div>
</template>
