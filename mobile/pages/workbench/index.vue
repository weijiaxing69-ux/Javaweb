<script setup>
import {ref} from 'vue'
import {onShow} from '@dcloudio/uni-app'
import {account,currentUser} from '../../services/auth.js'
const error=ref('')
onShow(async()=>{try{await currentUser();error.value=''}catch(e){if(e.status!==401)error.value=e.message}})
function work(){uni.navigateTo({url:'/pages/modules/fieldwork/index'})}
function settings(){uni.switchTab({url:'/pages/profile/index'})}
</script>
<template><view class="page"><view class="title">工作台</view><view class="text">{{ account.user?'欢迎，'+account.user.displayName:'登录后查看授权业务' }}</view><button @tap="work">单位、区域与任务管理</button><button @tap="settings">个人中心与通知</button><view v-if="error" class="text">{{ error }}</view><view class="text">其他业务入口将在开放后显示。</view></view></template>
