<script setup>
import { computed } from 'vue'
import { authState } from '../state/auth.js'
import { workbenchEntry } from '../config/navigation.js'

const home = computed(() => workbenchEntry(authState.user)?.to ?? '/')
</script>

<template>
  <main class="state-page">
    <p class="eyebrow">403</p>
    <h1>没有访问权限</h1>
    <p>当前账号的角色不包含该工作台模块。如有需要，请联系管理员调整角色授权。</p>
    <div class="state-actions">
      <RouterLink class="home-btn primary" :to="home">返回可访问页面</RouterLink>
      <RouterLink class="home-btn ghost" to="/">回到首页</RouterLink>
    </div>
  </main>
</template>
