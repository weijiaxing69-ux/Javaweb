<script setup>
import modules from '../../config/modules.json'
function open(key) { uni.navigateTo({ url: '/pages/modules/' + key + '/index' }) }
</script>
<template><view class="page"><view class="title">模块开发入口</view><view class="text">当前仅为开发导航。接入登录后按角色控制入口，后端校验权限。</view><button v-for="m in modules" :key="m.key" @click="open(m.key)">{{ m.title }}</button></view></template>
