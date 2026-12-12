<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import NotificationBell from './components/common/NotificationBell.vue'
import { authState, clearCurrentUser } from './state/auth.js'
import { logout } from './api/identity/auth.js'
import { PUBLIC_NAV, USER_MENU, displayRole, workbenchEntry } from './config/navigation.js'

const router = useRouter()
const route = useRoute()
const signingOut = ref(false)
const accountError = ref('')
const menuOpen = ref(false)
const userMenu = ref(null)

const user = computed(() => authState.user)
const isGuest = computed(() => !authState.user)
const userName = computed(() => user.value?.displayName || user.value?.username || '平台用户')
const userRole = computed(() => displayRole(user.value))
const workbench = computed(() => workbenchEntry(user.value))
/** 工作台内部使用自己的侧边栏，全局导航在那一层隐藏，避免两套导航打架。 */
const inWorkbench = computed(() => route.path.startsWith('/workbench'))
/** 登录、注册等全屏页不渲染全局导航。 */
const barePage = computed(() => ['/login', '/register', '/forgot-password', '/forbidden'].includes(route.path))

function isActive(to) {
  if (to === '/') return route.path === '/'
  if (to === '/knowledge') return route.path.startsWith('/knowledge')
  if (to === '/zhidao') return route.path.startsWith('/knowledge/chat')
  if (to === '/community') return route.path.startsWith('/community') && !route.path.includes('expert-questions')
  if (to === '/expert-questions') return route.path.includes('expert-questions')
  if (to === '/fieldwork') return route.path.startsWith('/fieldwork')
  return route.path.startsWith(to)
}

function closeMenu() {
  menuOpen.value = false
}

function onDocumentClick(event) {
  if (userMenu.value && !userMenu.value.contains(event.target)) closeMenu()
}

function onKeydown(event) {
  if (event.key === 'Escape') closeMenu()
}

async function signOut() {
  if (signingOut.value) return
  signingOut.value = true
  accountError.value = ''
  closeMenu()
  try {
    await logout()
    clearCurrentUser()
    await router.replace('/')
  } catch (error) {
    if (error.status === 401) {
      clearCurrentUser()
      await router.replace('/')
    } else accountError.value = error.message
  } finally {
    signingOut.value = false
  }
}

watch(() => route.fullPath, closeMenu)
onMounted(() => {
  document.addEventListener('click', onDocumentClick)
  document.addEventListener('keydown', onKeydown)
})
onBeforeUnmount(() => {
  document.removeEventListener('click', onDocumentClick)
  document.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <template v-if="barePage">
    <RouterView />
  </template>

  <template v-else-if="inWorkbench">
    <RouterView />
  </template>

  <template v-else>
    <header class="site-header">
      <RouterLink class="site-brand" to="/" aria-label="森知平台首页">
        <span class="site-brand-mark">森</span>
        <span class="site-brand-copy"><strong>森知</strong><small>野生动植物识别与知识服务平台</small></span>
      </RouterLink>

      <nav class="site-nav" aria-label="主导航">
        <RouterLink
          v-for="item in PUBLIC_NAV"
          :key="item.key"
          :to="item.to"
          class="site-nav-link"
          :class="{ 'is-active': isActive(item.to) }"
        >{{ item.label }}</RouterLink>
        <RouterLink
          v-if="workbench"
          :to="workbench.to"
          class="site-nav-link site-nav-workbench"
        >{{ workbench.label }}</RouterLink>
      </nav>

      <div class="site-actions">
        <template v-if="isGuest">
          <span class="site-guest">游客</span>
          <RouterLink class="site-link" :to="{ path: '/login', query: { redirect: route.fullPath } }">登录</RouterLink>
          <RouterLink class="site-btn" to="/register">注册</RouterLink>
        </template>
        <template v-else>
          <NotificationBell />
          <div ref="userMenu" class="user-menu">
            <button
              type="button"
              class="user-trigger"
              :aria-expanded="menuOpen"
              aria-haspopup="menu"
              @click.stop="menuOpen = !menuOpen"
            >
              <span class="user-avatar">{{ userName.slice(0, 1) }}</span>
              <span class="user-copy">
                <strong>{{ userName }}</strong>
                <small>{{ userRole }}</small>
              </span>
              <span class="user-caret" aria-hidden="true">⌄</span>
            </button>

            <div v-if="menuOpen" class="user-dropdown" role="menu">
              <RouterLink v-for="item in USER_MENU" :key="item.key" :to="item.to" class="user-dropdown-item" role="menuitem">
                {{ item.label }}
              </RouterLink>
              <span class="user-dropdown-sep" aria-hidden="true" />
              <button type="button" class="user-dropdown-item is-danger" role="menuitem" :disabled="signingOut" @click="signOut">
                {{ signingOut ? '退出中…' : '退出系统' }}
              </button>
            </div>
          </div>
        </template>
      </div>
    </header>

    <p v-if="accountError" class="shell-error" role="alert">{{ accountError }}</p>

    <main class="site-main">
      <RouterView />
    </main>

    <footer class="site-footer">
      <span>森知 · 野生动植物识别与知识服务平台</span>
    </footer>
  </template>
</template>
