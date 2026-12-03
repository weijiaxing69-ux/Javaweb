<script setup>
import { computed, onBeforeUnmount, onMounted, provide, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { knowledge, resetKnowledgeSession, write } from '../../api/knowledge/index.js'
import './knowledge.css'

const route = useRoute()
const router = useRouter()
const session = ref(null)
const loading = ref(true)
const submitting = ref(false)
const error = ref('')
const notice = ref('')
const credentials = reactive({ username: '', password: '' })

const canReview = computed(() => Boolean(session.value && (session.value.admin || session.value.roles?.includes('EXPERT'))))
const canAdmin = computed(() => Boolean(session.value?.admin))

provide('knowledgeSession', session)
provide('knowledgeCanReview', canReview)
provide('knowledgeCanAdmin', canAdmin)

const tabs = computed(() => [
  ['/knowledge', '概览'],
  ['/knowledge/taxa', '分类树'],
  ['/knowledge/species', '物种图鉴'],
  ['/knowledge/articles', '科普文章'],
  ['/knowledge/favorites', '我的收藏'],
  ['/knowledge/relations', '知识关系'],
  ['/knowledge/chat', '知道问答'],
  ...(canReview.value ? [['/knowledge/entities', '知识节点']] : [])
])

async function boot() {
  loading.value = true
  try {
    session.value = await knowledge('/session')
  } catch (ex) {
    if (ex.status !== 401) error.value = ex.message
    session.value = null
  } finally {
    loading.value = false
  }
}

async function login() {
  submitting.value = true
  error.value = ''
  notice.value = ''
  try {
    session.value = await knowledge('/session', {
      method: 'POST',
      body: JSON.stringify({ username: credentials.username, password: credentials.password })
    })
    credentials.password = ''
    notice.value = `已登录：${session.value.name}`
    if (route.path !== '/knowledge') router.push('/knowledge')
  } catch (ex) {
    error.value = ex.message
  } finally {
    submitting.value = false
  }
}

async function logout() {
  try {
    await write('/session', 'DELETE')
  } catch (ex) {
    if (ex.status !== 401) error.value = ex.message
  }
  resetKnowledgeSession()
  session.value = null
  router.push('/knowledge')
}

function expired() {
  const hadSession = Boolean(session.value)
  resetKnowledgeSession()
  session.value = null
  if (hadSession) error.value = '登录状态已失效，请重新登录。'
}

onMounted(() => {
  window.addEventListener('senzhi:knowledge-expired', expired)
  boot()
})

onBeforeUnmount(() => window.removeEventListener('senzhi:knowledge-expired', expired))

watch(() => route.path, () => {
  error.value = ''
  notice.value = ''
})
</script>

<template>
  <div class="kn">
    <div class="kn-heading">
      <div>
        <p class="eyebrow">森知 · 物种图鉴与知识服务</p>
        <h1>物种图鉴与知识服务</h1>
      </div>
      <div v-if="session" class="account">
        <span>{{ session.name }} · {{ session.admin ? '系统管理员' : canReview ? '专家' : '注册用户' }}</span>
        <button class="secondary" @click="logout">退出</button>
      </div>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" role="status">正在读取登录状态…</p>

    <form v-if="!loading && !session" class="login-form" @submit.prevent="login">
      <h2>登录知识服务</h2>
      <p class="hint">使用平台账号登录。物种维护需要专家或系统管理员身份。</p>
      <label>账号<input v-model="credentials.username" autocomplete="username" required maxlength="64" /></label>
      <label>密码<input v-model="credentials.password" type="password" autocomplete="current-password" required maxlength="100" /></label>
      <button :disabled="submitting">{{ submitting ? '登录中…' : '登录' }}</button>
    </form>

    <template v-if="session">
      <nav class="kn-tabs" aria-label="知识服务导航">
        <RouterLink v-for="[to, title] of tabs" :key="to" :to="to">{{ title }}</RouterLink>
      </nav>
      <RouterView v-slot="{ Component }">
        <component :is="Component" />
      </RouterView>
    </template>
  </div>
</template>
