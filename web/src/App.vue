<script setup>
import modules from './config/modules.json'
</script>
<template><header><RouterLink class="brand" to="/">森知平台</RouterLink><span>六人协作开发骨架</span></header>
<div class="layout"><nav aria-label="功能模块"><RouterLink to="/">工程首页</RouterLink><RouterLink v-for="m in modules" :key="m.key" :to="'/' + m.key">{{ m.title }}</RouterLink></nav><main><RouterView /></main></div></template>
