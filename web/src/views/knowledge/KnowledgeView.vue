<script setup>
import { computed, onBeforeUnmount, onMounted, provide, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { authState, clearCurrentUser } from '../../state/auth.js'
import { resetKnowledgeSession } from '../../api/knowledge/index.js'
import './knowledge.css'

const route = useRoute()
const router = useRouter()
const error = ref('')
const user = computed(() => authState.user)
const roles = computed(() => user.value?.roleCodes ?? [])
const canAdmin = computed(() => roles.value.some(role => ['SYSTEM_ADMIN', 'SUPER_ADMIN'].includes(role)))
const canReview = computed(() => canAdmin.value || roles.value.includes('EXPERT'))
const session = computed(() => user.value && ({
  id: user.value.id,
  name: user.value.displayName,
  roles: roles.value,
  admin: canAdmin.value
}))

provide('knowledgeSession', session)
provide('knowledgeCanReview', canReview)
provide('knowledgeCanAdmin', canAdmin)

const tabs = computed(() => [
  ['/knowledge', '知识首页'],
  ['/knowledge/taxa', '分类树'],
  ['/knowledge/species', '物种图鉴'],
  ['/knowledge/articles', '科普文章'],
  ['/knowledge/relations', '知识关系'],
  // 收藏与问答是个人数据，游客不显示入口。
  ...(user.value ? [['/knowledge/favorites', '我的收藏'], ['/knowledge/chat', '知道问答']] : []),
  ...(canReview.value ? [['/knowledge/entities', '知识节点']] : [])
])

function expired() {
  // 游客本来就没有登录状态，收到 401 不应跳转登录页。
  if (!authState.user) return
  resetKnowledgeSession()
  clearCurrentUser()
  error.value = '登录状态已失效，请重新登录。'
  router.replace('/login')
}

onMounted(() => window.addEventListener('senzhi:knowledge-expired', expired))
onBeforeUnmount(() => window.removeEventListener('senzhi:knowledge-expired', expired))
</script>

<template>
  <div class="kn">
    <section class="kn-hero">
      <div class="kn-hero-copy">
        <p class="eyebrow">FIELD GUIDE · KNOWLEDGE</p>
        <h1>物种图鉴与知识服务</h1>
        <p>从分类检索到物种档案，再到科普阅读与专家问答，把自然观察连接成可查阅的知识。</p>
      </div>
      <div class="kn-hero-side">
        <span class="kn-hero-mark" aria-hidden="true">森</span>
        <div><strong>{{ session?.name || '平台用户' }}</strong><span>{{ session?.admin ? '系统管理员' : canReview ? '认证专家' : '知识探索者' }}</span></div>
      </div>
      <div class="kn-hero-orbit orbit-one" aria-hidden="true" />
      <div class="kn-hero-orbit orbit-two" aria-hidden="true" />
    </section>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <nav class="kn-tabs" aria-label="知识服务导航">
      <RouterLink v-for="[to, title] of tabs" :key="to" :to="to">{{ title }}</RouterLink>
    </nav>
    <RouterView v-slot="{ Component }">
      <component :is="Component" />
    </RouterView>
  </div>
</template>
