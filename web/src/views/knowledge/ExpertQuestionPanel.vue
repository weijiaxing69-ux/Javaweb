<script setup>
import { computed, onMounted, ref } from 'vue'
import { knowledge, write } from '../../api/knowledge/index.js'

// 专家问题页：查看从“知道问答”转来的未命中问题，受理并答复。
// 答复会写回提问人的原会话，用户刷新会话即可看到“专家答复”。
const rows = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 20
const status = ref('UNASSIGNED')
const selected = ref(null)
const reply = ref('')
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')

const statusLabels = {
  UNASSIGNED: '待分派',
  PENDING_ACCEPT: '待受理',
  PROCESSING: '处理中',
  WAITING_SUPPLEMENT: '待补充',
  ANSWERED: '已答复',
  CLOSED: '已关闭'
}
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

async function load() {
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({ page: page.value, pageSize })
    if (status.value) params.set('status', status.value)
    const result = await knowledge(`/expert-questions?${params}`)
    rows.value = result.items
    total.value = result.total
    page.value = result.page
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

async function open(row) {
  error.value = ''
  notice.value = ''
  reply.value = ''
  try {
    selected.value = await knowledge(`/expert-questions/${row.id}`)
  } catch (ex) {
    error.value = ex.message
  }
}

async function accept() {
  if (!selected.value) return
  saving.value = true
  error.value = ''
  try {
    selected.value = await write(`/expert-questions/${selected.value.id}/accept`, 'POST')
    notice.value = '已受理，可以开始答复'
    await load()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

async function sendReply() {
  if (!selected.value || !reply.value.trim()) return
  saving.value = true
  error.value = ''
  try {
    selected.value = await write(`/expert-questions/${selected.value.id}/reply`, 'POST', {
      content: reply.value.trim()
    })
    reply.value = ''
    notice.value = '答复已发送，并已回写到提问人的问答会话'
    await load()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

function search() {
  page.value = 1
  selected.value = null
  load()
}

function turn(delta) {
  page.value += delta
  selected.value = null
  load()
}

onMounted(load)
</script>

<template>
  <div class="kn-panel">
    <div class="panel-heading">
      <div>
        <h2>专家问题</h2>
        <p class="hint">知道问答未命中知识库时，用户可以把该轮回答转为专家问题；答复会自动回写到原会话。</p>
      </div>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <form class="toolbar" @submit.prevent="search">
      <select v-model="status" aria-label="问题状态" @change="search">
        <option value="">全部状态</option>
        <option v-for="(label, value) in statusLabels" :key="value" :value="value">{{ label }}</option>
      </select>
      <button>刷新</button>
    </form>

    <p v-if="loading" role="status">正在读取专家问题…</p>
    <div v-else class="table-wrap">
      <table>
        <thead><tr><th>问题</th><th>提问人</th><th>状态</th><th>受理专家</th><th>时间</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id">
            <td>{{ row.title }}</td>
            <td>{{ row.askerName }}</td>
            <td><span class="badge" :class="'status-' + String(row.status).toLowerCase()">{{ statusLabels[row.status] || row.status }}</span></td>
            <td>{{ row.assignedExpertName || '未分派' }}</td>
            <td>{{ String(row.createdAt || '').replace('T', ' ').slice(0, 16) }}</td>
            <td class="row-actions"><button class="link-button" @click="open(row)">查看/答复</button></td>
          </tr>
          <tr v-if="!rows.length"><td colspan="6" class="empty">暂无专家问题</td></tr>
        </tbody>
      </table>
    </div>

    <div class="pagination">
      <span>共 {{ total }} 条 · 第 {{ page }} / {{ totalPages }} 页</span>
      <button class="secondary" :disabled="page <= 1" @click="turn(-1)">上一页</button>
      <button class="secondary" :disabled="page >= totalPages" @click="turn(1)">下一页</button>
    </div>

    <section v-if="selected" class="kn-panel">
      <div class="panel-heading">
        <div>
          <h3>{{ selected.title }}</h3>
          <p class="hint">提问人：{{ selected.askerName }} · 状态：{{ statusLabels[selected.status] || selected.status }}</p>
        </div>
        <button class="secondary" @click="selected = null">关闭</button>
      </div>
      <p class="pre">{{ selected.background }}</p>

      <div v-if="selected.messages?.length" class="references">
        <strong>答复记录</strong>
        <ul>
          <li v-for="message in selected.messages" :key="message.id">
            <strong>{{ message.authorName }}</strong>：{{ message.content }}
            <span class="muted">（{{ String(message.createdAt || '').replace('T', ' ').slice(0, 16) }}）</span>
          </li>
        </ul>
      </div>
      <p v-else class="hint">还没有答复记录。</p>

      <div class="toolbar">
        <button v-if="['UNASSIGNED', 'PENDING_ACCEPT'].includes(selected.status)" :disabled="saving" @click="accept">受理该问题</button>
      </div>
      <p v-if="['UNASSIGNED', 'PENDING_ACCEPT'].includes(selected.status)" class="hint">专家请先受理；管理员可直接答复。</p>
      <form v-if="!['ANSWERED', 'CLOSED'].includes(selected.status)" class="chat-input" @submit.prevent="sendReply">
        <textarea v-model="reply" rows="4" maxlength="20000" placeholder="输入专家答复，发送后会追加到提问人的问答会话" />
        <button :disabled="saving || !reply.trim()">{{ saving ? '发送中…' : '发送答复' }}</button>
      </form>
      <p v-else class="hint">{{ selected.status === 'ANSWERED' ? '该问题已答复。' : '该问题已关闭。' }}</p>
    </section>
  </div>
</template>
