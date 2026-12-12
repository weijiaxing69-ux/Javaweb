<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listNotifications, readNotification } from '../../api/identity/notifications.js'

const router = useRouter()
const open = ref(false)
const items = ref([])
const unread = ref(0)
const error = ref('')
const root = ref(null)

/** 通知对象 → 站内页面。 */
function targetLink(item) {
  if (!item.targetId) return null
  switch (item.targetType) {
    case 'FIELD_TASK': return `/fieldwork/tasks/${item.targetId}`
    case 'EXPERT_QUESTION': return `/community/expert-questions/${item.targetId}`
    case 'POST': return `/community/posts/${item.targetId}`
    case 'EXPERT_APPLICATION': return `/community/expert-applications/${item.targetId}`
    default: return null
  }
}

async function refresh() {
  try {
    const result = await listNotifications({ unread: true, pageSize: 5 })
    items.value = result.items ?? []
    unread.value = result.unreadCount ?? 0
    error.value = ''
  } catch (exception) {
    error.value = exception.message
  }
}

async function show() {
  open.value = !open.value
  if (open.value) await refresh()
}

async function markRead(item) {
  try {
    await readNotification(item.id)
    await refresh()
  } catch (exception) {
    error.value = exception.message
  }
}

async function openItem(item) {
  const to = targetLink(item)
  if (!item.readAt) await markRead(item)
  open.value = false
  if (to) router.push(to)
}

function goAll() {
  open.value = false
  router.push('/notifications')
}

function onDocumentClick(event) {
  if (root.value && !root.value.contains(event.target)) open.value = false
}

onMounted(() => {
  refresh()
  document.addEventListener('click', onDocumentClick)
})
onBeforeUnmount(() => document.removeEventListener('click', onDocumentClick))
</script>

<template>
  <div ref="root" class="notification-bell">
    <button type="button" class="bell-trigger" :aria-expanded="open" @click.stop="show">
      通知<template v-if="unread">（{{ unread }}）</template>
    </button>

    <div v-if="open" class="notification-popover">
      <header class="popover-head">
        <strong>未读提醒</strong>
        <span>显示最近 5 条</span>
      </header>

      <p v-if="error" class="popover-error" role="alert">{{ error }}</p>
      <p v-if="!items.length && !error" class="popover-empty">暂无未读提醒</p>

      <ul v-else class="popover-list">
        <li v-for="item in items" :key="item.id">
          <button type="button" class="popover-item" @click="openItem(item)">
            <span class="popover-content">{{ item.content }}</span>
            <small>{{ item.createdAt?.replace('T', ' ').slice(0, 16) }}</small>
          </button>
          <button type="button" class="popover-read" @click.stop="markRead(item)">标为已读</button>
        </li>
      </ul>

      <footer class="popover-foot">
        <button type="button" class="popover-more" @click="goAll">查看更多通知 →</button>
      </footer>
    </div>
  </div>
</template>

<style scoped>
.notification-bell { position: relative; }
.bell-trigger {
  padding: 8px 14px;
  color: #2f4a3a;
  background: #fff;
  border: 1px solid #cfdfd4;
  border-radius: 999px;
  font: inherit;
  font-size: 13px;
  font-weight: 600;
}
.bell-trigger:hover { background: #f1f7f2; border-color: #a9c4b0; }

.notification-popover {
  position: absolute;
  z-index: 40;
  top: calc(100% + 10px);
  right: 0;
  width: min(360px, 86vw);
  overflow: hidden;
  background: #fff;
  border: 1px solid var(--line, #dfe8e1);
  border-radius: 14px;
  box-shadow: 0 20px 46px rgba(24, 57, 40, .16);
}
.popover-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  padding: 13px 16px 11px;
  border-bottom: 1px solid #eef3ef;
}
.popover-head strong { color: #17372b; font-size: 14px; }
.popover-head span { color: #8a9a90; font-size: 11.5px; }

.popover-error { margin: 10px 16px; color: #8b332e; font-size: 12.5px; }
.popover-empty { margin: 0; padding: 22px 16px; color: #8a9a90; font-size: 13px; text-align: center; }

.popover-list { max-height: 320px; margin: 0; padding: 0; overflow: auto; list-style: none; }
.popover-list li {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 11px 14px;
  border-bottom: 1px solid #f1f5f2;
}
.popover-list li:last-child { border-bottom: 0; }
.popover-item {
  display: grid;
  flex: 1;
  gap: 3px;
  padding: 0;
  text-align: left;
  background: none;
  border: 0;
  font: inherit;
}
.popover-content { color: #2c4738; font-size: 13px; line-height: 1.6; }
.popover-item small { color: #8a9a90; font-size: 11.5px; }
.popover-item:hover .popover-content { color: #1f5a3d; }
.popover-read {
  flex: 0 0 auto;
  padding: 3px 8px;
  color: #5c7364;
  background: #f4f8f4;
  border: 1px solid #dbe9de;
  border-radius: 7px;
  font: inherit;
  font-size: 11.5px;
}
.popover-read:hover { background: #e9f3ec; }

.popover-foot { padding: 10px 14px; border-top: 1px solid #eef3ef; }
.popover-more {
  width: 100%;
  padding: 7px;
  color: #2f6248;
  background: none;
  border: 0;
  border-radius: 8px;
  font: inherit;
  font-size: 12.5px;
  font-weight: 650;
}
.popover-more:hover { background: #f1f7f2; }
</style>
