<script setup>
defineProps({ module: { type: Object, required: true } })
</script>
<template><h1>{{ module.title }}</h1><p>负责人：{{ module.owner }}</p><h2>开发范围</h2><p>{{ module.scope }}</p><p class="notice">待开发：此页仅定义模块边界，没有真实业务列表或操作。</p></template>
