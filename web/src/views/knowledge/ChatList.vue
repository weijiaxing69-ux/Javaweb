<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { knowledge, write } from '../../api/knowledge/index.js'
import { dateText } from './utils.js'

// 知道问答会话列表：每个会话是一段独立对话，进入后可查看消息和引用。
const router = useRouter()
const rows = ref([])
const total = ref(0)
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')
const title = ref('')
const filters = reactive({ page: 1, pageSize: 20 })
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / filters.pageSize)))

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await knowledge(`/chat-sessions?page=${filters.page}&pageSize=${filters.pageSize}`)
    rows.value = result.items
    total.value = result.total
    filters.page = result.page
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// 新建成功后直接进入对话页，减少一次点击。
async function create() {
  saving.value = true
  error.value = ''
  try {
    const result = await write('/chat-sessions', 'POST', { title: title.value })
    title.value = ''
    router.push(`/knowledge/chat/${result.id}`)
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 删除会话是逻辑删除，历史消息仍保留在数据库中供审计。
async function remove(row) {
  if (!confirm(`确认删除会话“${row.title}”？消息记录会保留历史。`)) return
  saving.value = true
  error.value = ''
  try {
    await write(`/chat-sessions/${row.id}`, 'DELETE')
    notice.value = '会话已删除'
    await load()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

function page(delta) {
  filters.page += delta
  load()
}

onMounted(load)
</script>

<template>
  <div class="kn-panel">
    <div class="panel-heading">
      <div>
        <h2>知道问答</h2>
        <p class="hint">基于知识库进行模板问答。回答会标注真实引用的知识节点，便于核对来源。</p>
      </div>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <form class="toolbar" @submit.prevent="create">
      <input v-model="title" required maxlength="160" aria-label="新会话标题" placeholder="新会话标题，例如：校园常见鸟类" />
      <button :disabled="saving || !title.trim()">新建会话</button>
    </form>

    <p v-if="loading" role="status">正在读取会话…</p>
    <template v-else>
      <p v-if="!rows.length" class="empty">还没有会话。新建一个会话开始提问。</p>
      <div v-else class="chat-session-list">
        <article v-for="row in rows" :key="row.id" class="chat-session">
          <div>
            <RouterLink :to="`/knowledge/chat/${row.id}`"><strong>{{ row.title }}</strong></RouterLink>
            <span class="muted">更新于 {{ dateText(row.updatedAt) }}</span>
          </div>
          <div class="row-actions">
            <RouterLink :to="`/knowledge/chat/${row.id}`">继续对话</RouterLink>
            <button class="link-danger" :disabled="saving" @click="remove(row)">删除</button>
          </div>
        </article>
      </div>
      <div class="pagination">
        <span>共 {{ total }} 个会话 · 第 {{ filters.page }} / {{ totalPages }} 页</span>
        <button class="secondary" :disabled="filters.page <= 1" @click="page(-1)">上一页</button>
        <button class="secondary" :disabled="filters.page >= totalPages" @click="page(1)">下一页</button>
      </div>
    </template>
  </div>
</template>
