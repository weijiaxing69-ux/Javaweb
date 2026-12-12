<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { authState, clearCurrentUser } from '../../state/auth.js'
import { logout } from '../../api/identity/auth.js'
import { displayRole, workbenchEntry, workbenchMenu } from '../../config/navigation.js'

const router = useRouter()
const route = useRoute()
const signingOut = ref(false)
const error = ref('')

const user = computed(() => authState.user)
const userName = computed(() => user.value?.displayName || user.value?.username || '平台用户')
const roleName = computed(() => displayRole(user.value))
const entry = computed(() => workbenchEntry(user.value))
const menu = computed(() => workbenchMenu(user.value))

function isMenuActive(item) {
  if (item.key === 'ground-tasks') return route.path === '/workbench/tasks' && route.query.method === 'GROUND'
  if (item.key === 'drone-tasks') return route.path === '/workbench/tasks' && route.query.method === 'DRONE'
  if (item.key === 'tasks') return route.path === '/workbench/tasks' && !route.query.method
  return route.path === item.to
}

async function signOut() {
  if (signingOut.value) return
  signingOut.value = true
  try {
    await logout()
  } catch {
    // 会话已失效时也按退出处理
  } finally {
    clearCurrentUser()
    signingOut.value = false
    await router.replace('/')
  }
}
</script>

<template>
  <div class="wb">
    <aside class="wb-side">
      <RouterLink class="wb-brand" to="/">
        <span class="wb-brand-mark">森</span>
        <span class="wb-brand-copy"><strong>森知</strong><small>{{ entry?.label || '管理工作台' }}</small></span>
      </RouterLink>

      <p class="wb-side-label">管理菜单</p>
      <nav class="wb-nav" aria-label="工作台菜单">
        <div v-for="item in menu" :key="item.key" class="wb-nav-group">
          <RouterLink
            :to="item.to"
            class="wb-nav-link"
            :class="{ 'is-active': isMenuActive(item) }"
          >
            <span class="wb-nav-icon" aria-hidden="true">{{ item.icon }}</span>
            <span>{{ item.label }}</span>
          </RouterLink>
          <div v-if="item.children?.length" class="wb-nav-children">
            <RouterLink
              v-for="child in item.children"
              :key="child.key"
              :to="child.to"
              class="wb-nav-child"
              :class="{ 'is-active': isMenuActive(child) }"
            >{{ child.label }}</RouterLink>
          </div>
        </div>
      </nav>

      <div class="wb-side-foot">
        <div class="wb-user">
          <span class="wb-user-avatar">{{ userName.slice(0, 1) }}</span>
          <span class="wb-user-copy"><strong>{{ userName }}</strong><small>{{ roleName }}</small></span>
        </div>
        <RouterLink class="wb-foot-link" to="/">← 返回前台</RouterLink>
        <button type="button" class="wb-foot-link wb-signout" :disabled="signingOut" @click="signOut">
          {{ signingOut ? '退出中…' : '退出系统' }}
        </button>
      </div>
    </aside>

    <div class="wb-main">
      <p v-if="error" class="wb-error" role="alert">{{ error }}</p>
      <RouterView />
    </div>
  </div>
</template>
