<script setup>
import { nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { knowledge, write } from '../../api/knowledge/index.js'
import { entityTypeLabels } from './utils.js'

// 知道问答对话页：加载会话和消息，提问后把用户消息与助手回答追加到列表。
const route = useRoute()
const router = useRouter()
const session = ref(null)
const messages = ref([])
const content = ref('')
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')
const thread = ref(null)

async function load() {
  loading.value = true
  error.value = ''
  try {
    session.value = await knowledge(`/chat-sessions/${route.params.id}`)
    messages.value = session.value.messages || []
    await scrollDown()
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// nextTick 等 DOM 更新完成后再滚动到底部，否则拿不到新消息的高度。
async function scrollDown() {
  await nextTick()
  if (thread.value) thread.value.scrollTop = thread.value.scrollHeight
}

// 提问接口一次返回 userMessage 和 assistantMessage，前端直接追加，
// 不需要再重新拉取整个会话。
async function ask() {
  const text = content.value.trim()
  if (!text) return
  saving.value = true
  error.value = ''
  notice.value = ''
  try {
    const result = await write(`/chat-sessions/${route.params.id}/messages`, 'POST', { content: text })
    messages.value.push(result.userMessage, result.assistantMessage)
    if (result.expertQuestionSuggested) notice.value = '知识库暂无直接匹配条目，可考虑使用专家求助。'
    content.value = ''
    await scrollDown()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 未命中知识库的助手回答可以转成专家问题；同一回答重复提交会返回已有工单。
async function handoff(message) {
  saving.value = true
  error.value = ''
  notice.value = ''
  try {
    const result = await write(`/chat-sessions/${route.params.id}/expert-questions`, 'POST', {
      messageId: message.id
    })
    notice.value = `已提交专家求助（编号 ${result.id}，状态 ${result.status}）`
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 重命名使用浏览器 prompt，保持演示代码简洁；生产项目可以换成对话框组件。
async function rename() {
  const title = prompt('新的会话标题', session.value.title)
  if (title == null || !title.trim() || title === session.value.title) return
  saving.value = true
  error.value = ''
  try {
    session.value = await write(`/chat-sessions/${route.params.id}`, 'PATCH', { title: title.trim() })
    notice.value = '会话标题已更新'
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

async function remove() {
  if (!confirm('确认删除当前会话？')) return
  saving.value = true
  try {
    await write(`/chat-sessions/${route.params.id}`, 'DELETE')
    router.push('/knowledge/chat')
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="kn-panel">
    <div class="toolbar">
      <RouterLink to="/knowledge/chat">← 返回会话列表</RouterLink>
      <template v-if="session">
        <button class="secondary" :disabled="saving" @click="rename">重命名</button>
        <button class="danger" :disabled="saving" @click="remove">删除会话</button>
      </template>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" role="status">正在读取会话…</p>

    <template v-else-if="session">
      <h2>{{ session.title }}</h2>
      <div ref="thread" class="chat-thread">
        <p v-if="!messages.length" class="empty">还没有消息，输入一个关于物种或知识条目的问题开始对话。</p>
        <div v-for="message in messages" :key="message.id" class="chat-message" :class="message.messageType === 'USER' ? 'from-user' : 'from-assistant'">
          <span class="chat-role">{{ message.messageType === 'USER' ? '我' : message.answerMode === 'EXPERT' ? '专家' : '知道' }}</span>
          <div class="chat-bubble">
            <p class="pre">{{ message.content }}</p>
            <div v-if="message.references?.length" class="references">
              <strong>引用知识节点</strong>
              <ul>
                <li v-for="(reference, index) in message.references" :key="reference.id || index">
                  {{ reference.entityName || reference.entityId }}
                  <span class="badge">{{ entityTypeLabels[reference.entityType] || reference.entityType }}</span>
                  <span v-if="reference.note" class="muted">（{{ reference.note }}）</span>
                </li>
              </ul>
            </div>
            <p v-else-if="message.messageType === 'ASSISTANT' && message.answerMode && message.answerMode !== 'EXPERT'" class="hint">本回答未引用知识节点</p>
            <button v-if="message.messageType === 'ASSISTANT' && !message.references?.length && message.answerMode !== 'EXPERT'"
                    class="link-button" :disabled="saving" @click="handoff(message)">转专家求助</button>
          </div>
        </div>
      </div>

      <form class="chat-input" @submit.prevent="ask">
        <textarea v-model="content" rows="3" maxlength="2000" required placeholder="输入问题，例如：这个物种生活在什么生境？" />
        <button :disabled="saving || !content.trim()">{{ saving ? '回答中…' : '提问' }}</button>
      </form>
      <p class="hint">当前为模板问答模式，回答由知识库匹配生成，并附带真实引用；不会调用外部大模型。</p>
    </template>
  </div>
</template>
