<script setup>defineProps({ module: { type: Object, required: true } })</script>
<template><view class="page"><view class="title">{{ module.title }}</view><view class="text">负责人：{{ module.owner }}</view><view class="text">{{ module.scope }}</view><view class="text">待开发：此页仅定义模块范围。</view></view></template>
