<script setup>
import modules from './config/modules.json'
</script>
<template><header><RouterLink class="brand" to="/">森知平台</RouterLink><span>野生动植物识别与知识服务</span></header>
<div class="layout"><nav aria-label="功能模块"><RouterLink to="/">工程首页</RouterLink><RouterLink v-for="m in modules" :key="m.key" :to="'/' + m.key">{{ m.title }}</RouterLink></nav><main><RouterView /></main></div></template>
