<script setup>
import {ref} from 'vue'
import {onShow} from '@dcloudio/uni-app'
import {account,currentUser,logout,clearLocalSession} from '../../services/auth.js'
import {getApiBaseUrl,setApiBaseUrl,serverLabel,IS_H5} from '../../config/env.js'
import {request} from '../../services/http.js'
import Inbox from '../../components/Inbox.vue'
const address=ref(getApiBaseUrl()),error=ref(''),message=ref(''),busy=ref(false)
onShow(async()=>{address.value=getApiBaseUrl();try{await currentUser()}catch(e){if(e.status!==401)message.value='请检查服务连接后登录'}})
function save(){try{if(!IS_H5&&!address.value.trim())throw Error('App和小程序需要填写电脑局域网地址');setApiBaseUrl(address.value);clearLocalSession();message.value='连接地址已保存，请重新登录';error.value=''}catch(e){error.value=e.message}}
async function check(){busy.value=true;try{const result=await request('/api/fieldwork/status');message.value=result.database==='UP'?'服务及数据库连接正常':'服务状态异常';error.value=''}catch(e){error.value=e.message}finally{busy.value=false}}
async function exit(){try{await logout();message.value='已退出登录'}catch(e){error.value=e.message}}
function work(){uni.navigateTo({url:'/pages/modules/fieldwork/index'})}
</script>
<template><view class="page"><view class="title">我的</view><view class="panel"><text v-if="account.user">{{ account.user.displayName }}</text><text v-else>尚未登录</text><view v-if="account.user" class="text">角色：{{ account.user.roleCodes.join('、') }}</view><button v-if="account.user" @tap="exit">退出登录</button><button v-else @tap="work">登录工作台</button></view><Inbox v-if="account.user"/><view class="panel"><view class="heading">服务连接</view><text class="hint">手机App请填写电脑局域网IP和移动服务端口18080。修改后需要重新登录。</text><text v-if="IS_H5" class="hint">浏览器版通常留空，自动使用当前站点的接口代理。</text><input v-model="address" placeholder="http://电脑局域网IP:18080"/><view class="text">当前：{{ serverLabel() }}</view><button @tap="save">保存地址</button><button :disabled="busy" @tap="check">{{ busy?'检查中…':'检查服务连接' }}</button></view><view v-if="error" class="error">{{ error }}</view><view v-if="message" class="message">{{ message }}</view></view></template>
<style scoped>.panel{padding:28rpx;margin:24rpx 0;background:white;border:1px solid #d4e1d7;border-radius:12rpx}.heading{font-size:34rpx;font-weight:600}.hint{display:block;font-size:26rpx;color:#617566;line-height:1.7;margin:18rpx 0}input{height:88rpx;box-sizing:border-box;padding:20rpx;background:#eff4f0;border-radius:8rpx;margin:20rpx 0}.error{color:#923c32}.message{color:#225d3e}</style>
