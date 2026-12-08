<script setup>
import { computed, onBeforeUnmount, onMounted, provide, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { knowledge, resetKnowledgeSession, write } from '../../api/knowledge/index.js'
import './knowledge.css'

// 知识模块的父页面：负责登录状态、权限计算和二级导航。
// 子页面通过 inject 拿到 session/canReview，不需要每个页面重复请求登录信息。
const route = useRoute()
const router = useRouter()
const session = ref(null)
const loading = ref(true)
const submitting = ref(false)
const error = ref('')
const notice = ref('')
const credentials = reactive({ username: '', password: '' })

// 专家或系统管理员可以审核、维护分类/物种/知识节点；只有管理员能维护分类树。
const canReview = computed(() => Boolean(session.value && (session.value.admin || session.value.roles?.includes('EXPERT'))))
const canAdmin = computed(() => Boolean(session.value?.admin))

// provide/inject 是 Vue 的跨层级传值方式，避免逐层传 props。
provide('knowledgeSession', session)
provide('knowledgeCanReview', canReview)
provide('knowledgeCanAdmin', canAdmin)

// 导航项按权限动态生成：知识节点维护只对专家/管理员显示。
const tabs = computed(() => [
  ['/knowledge', '概览'],
  ['/knowledge/taxa', '分类树'],
  ['/knowledge/species', '物种图鉴'],
  ['/knowledge/articles', '科普文章'],
  ['/knowledge/favorites', '我的收藏'],
  ['/knowledge/relations', '知识关系'],
  ['/knowledge/chat', '知道问答'],
  ...(canReview.value ? [['/knowledge/entities', '知识节点'], ['/knowledge/expert-questions', '专家问题']] : [])
])

// 页面加载时先读取 /session；401 表示未登录，不当作错误提示。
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

// 登录成功后，api 层会保存 csrfToken；这里清空密码框并跳回模块首页。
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

// 退出登录：DELETE /session，后端会销毁 Session；前端同时清空本地 CSRF Token。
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

// 监听 api 层广播的 401 事件，统一回到登录表单。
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

// 组件卸载时移除全局事件监听，避免重复绑定和内存泄漏。
onBeforeUnmount(() => window.removeEventListener('senzhi:knowledge-expired', expired))

// 切换路由时清空上一页的提示信息。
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
