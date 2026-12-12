<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listNotifications, readNotification, readAllNotifications } from '../../api/identity/notifications.js'
import BackLink from '../../components/common/BackLink.vue'

const TARGET_LABEL = {
  FIELD_TASK: '野外任务',
  EXPERT_QUESTION: '专家问答',
  POST: '社区帖子',
  EXPERT_APPLICATION: '专家申请'
}

const router = useRouter()
const tab = ref('unread')          // unread | all
const rows = ref([])
const total = ref(0)
const unreadCount = ref(0)
const page = ref(1)
const pageSize = 20
const loading = ref(true)
const error = ref('')
const notice = ref('')
const busyId = ref(null)

const pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

function targetLink(row) {
  if (!row.targetId) return null
  switch (row.targetType) {
    case 'FIELD_TASK': return `/fieldwork/tasks/${row.targetId}`
    case 'EXPERT_QUESTION': return `/community/expert-questions/${row.targetId}`
    case 'POST': return `/community/posts/${row.targetId}`
    case 'EXPERT_APPLICATION': return `/community/expert-applications/${row.targetId}`
    default: return null
  }
}

function isUnread(row) {
  return !row.readAt
}

async function load(target = page.value) {
  loading.value = true
  error.value = ''
  try {
    const result = await listNotifications({
      unread: tab.value === 'unread',
      page: target,
      pageSize
    })
    rows.value = result.items ?? []
    total.value = result.total ?? 0
    unreadCount.value = result.unreadCount ?? 0
    page.value = result.page ?? target
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

function switchTab(next) {
  tab.value = next
  load(1)
}

async function markRead(row) {
  if (!isUnread(row) || busyId.value) return
  busyId.value = row.id
  try {
    await readNotification(row.id)
    notice.value = '已标为已读'
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    busyId.value = null
  }
}

async function markAll() {
  if (!unreadCount.value) return
  try {
    const count = await readAllNotifications()
    notice.value = `已将 ${count} 条通知标为已读`
    await load(1)
  } catch (exception) {
    error.value = exception.message
  }
}

async function open(row) {
  const to = targetLink(row)
  if (isUnread(row)) await markRead(row)
  if (to) router.push(to)
}

onMounted(() => load(1))
</script>

<template>
  <div class="page-narrow">
    <BackLink label="返回" />

    <header class="page-head">
      <p class="eyebrow">NOTIFICATIONS</p>
      <h1>通知中心</h1>
      <p class="page-desc">任务分派、专家答复、审核结果等提醒都会出现在这里；未读数量显示在顶部铃铛。</p>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <div class="filter-bar">
      <div class="tab-bar">
        <button type="button" :class="{ active: tab === 'unread' }" @click="switchTab('unread')">
          未读 <span class="tab-count">{{ unreadCount }}</span>
        </button>
        <button type="button" :class="{ active: tab === 'all' }" @click="switchTab('all')">全部</button>
      </div>
      <button type="button" class="link-btn" :disabled="!unreadCount" @click="markAll">全部标为已读</button>
      <span class="filter-total">共 {{ total }} 条</span>
    </div>

    <p v-if="loading" class="wb-loading">正在读取通知…</p>

    <section v-else class="panel">
      <ul class="notification-list">
        <li v-for="row in rows" :key="row.id" :class="{ unread: isUnread(row) }">
          <button type="button" class="notification-main" @click="open(row)">
            <span class="notification-content">{{ row.content }}</span>
            <span class="notification-meta">
              <span v-if="TARGET_LABEL[row.targetType]" class="tag">{{ TARGET_LABEL[row.targetType] }}</span>
              <span class="muted">{{ row.createdAt?.replace('T', ' ').slice(0, 16) }}</span>
              <span v-if="isUnread(row)" class="tag tag-warn">未读</span>
            </span>
          </button>
          <button v-if="isUnread(row)" type="button" class="link-btn" :disabled="busyId === row.id" @click="markRead(row)">标为已读</button>
        </li>
        <li v-if="!rows.length" class="panel-empty">{{ tab === 'unread' ? '没有未读通知' : '暂无通知' }}</li>
      </ul>

      <div class="pager">
        <span>共 {{ total }} 条 · 第 {{ page }} / {{ pages }} 页</span>
        <button type="button" :disabled="page <= 1" @click="load(page - 1)">上一页</button>
        <button type="button" :disabled="page >= pages" @click="load(page + 1)">下一页</button>
      </div>
    </section>
  </div>
</template>
