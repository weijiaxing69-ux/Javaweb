<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { authState } from '../../state/auth.js'
import { defaultWorkbenchPath } from '../../config/navigation.js'

const router = useRouter()

onMounted(() => router.replace(defaultWorkbenchPath(authState.user)))
</script>

<template>
  <p class="wb-loading">正在进入工作台…</p>
</template>
