<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { clearWorkflowRole, workflowRole, homeForRole, roles } from './auth/workflowRole.js'
import { endSession } from './api/identity/session.js'

const route = useRoute()
const router = useRouter()
const isLogin = computed(() => route.path === '/login')
const manager = computed(() => workflowRole.value === roles.manager)
const admin = computed(() => workflowRole.value === roles.admin)
const roleTitle = computed(() => manager.value ? '单位管理员' : admin.value ? '平台管理员' : '外业执行人员')
const navItems = computed(() => manager.value
  ? [
      { label: '地面计划', to: '/manager/ground', icon: '◎' },
      { label: '无人机计划', to: '/manager/drone', icon: '⌁' },
      { label: '执行概览', to: '/manager/overview', icon: '◫' },
      { label: '执行数据表', to: '/records', icon: '▦' }
    ]
  : admin.value
    ? [{ label: '执行数据表', to: '/records', icon: '▦' }]
    : [
        { label: '地面执行', to: '/field/ground', icon: '◎' },
        { label: '无人机执行', to: '/field/drone', icon: '⌁' },
        { label: '执行数据表', to: '/records', icon: '▦' }
      ])

async function signOut() {
  try { await endSession() } catch { /* 会话过期时也清理浏览器里的演示身份 */ }
  clearWorkflowRole()
  router.push('/login')
}
</script>

<template>
  <RouterView v-if="isLogin" />
  <div v-else class="app-shell">
    <aside class="app-sidebar">
      <RouterLink class="brand-lockup" :to="homeForRole()">
        <span class="brand-mark">森</span>
        <span><strong>森知</strong><small>野外调查协作平台</small></span>
      </RouterLink>
      <div class="workspace-label">数据工作台</div>
      <nav class="side-nav" aria-label="执行数据管理">
        <RouterLink v-for="item in navItems" :key="item.to" :to="item.to" class="side-link">
          <span class="nav-icon">{{ item.icon }}</span><span>{{ item.label }}</span>
        </RouterLink>
      </nav>
      <div class="sidebar-spacer" />
      <div class="sidebar-profile">
        <div class="avatar">{{ admin ? '管' : manager ? '负' : '外' }}</div>
        <div class="profile-copy"><strong>{{ roleTitle }}</strong></div>
        <button class="icon-button" type="button" title="切换角色" aria-label="切换角色" @click="signOut">↗</button>
      </div>
    </aside>

    <div class="app-main-column">
      <header class="topbar">
        <div class="breadcrumb"><span>森知平台</span><i>/</i><strong>{{ route.meta.title || '任务执行' }}</strong></div>
        <div class="topbar-right"><span class="role-pill">{{ roleTitle }}</span></div>
      </header>
      <main class="app-content"><RouterView /></main>
      <footer class="app-footer">森知野外调查协作平台 <span>·</span> 执行数据基础 CRUD 演示</footer>
    </div>
  </div>
</template>
