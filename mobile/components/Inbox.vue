<script setup>
import {ref} from 'vue'
import {request} from '../services/http.js'
const open=ref(false),items=ref([]),total=ref(0),page=ref(1),unread=ref(0),error=ref('')
async function load(){try{const result=await request('/api/identity/notifications?page='+page.value+'&pageSize=10');items.value=result.items;total.value=result.total;page.value=result.page;unread.value=result.unreadCount;error.value=''}catch(e){error.value=e.message}}
async function toggle(){open.value=!open.value;if(open.value)await load()}
async function read(item){try{await request('/api/identity/notifications/'+item.id+'/read',{method:'POST',data:{}});await load()}catch(e){error.value=e.message}}
async function visit(item){await read(item);if(item.targetType==='FIELD_TASK')uni.navigateTo({url:'/pages/modules/fieldwork/tasks/detail?id='+item.targetId})}
async function next(delta){page.value+=delta;await load()}
</script>
<template><view class="inbox"><button size="mini" @tap="toggle">通知{{ unread?'（'+unread+'条未读）':'' }}</button><view v-if="open"><text v-if="error" class="error">{{ error }}</text><view v-for="item of items" :key="item.id" class="notice"><text>{{ item.content }}</text><text class="time">{{ item.createdAt }}</text><view><button v-if="!item.readAt" size="mini" @tap="read(item)">标为已读</button><button v-if="item.targetType==='FIELD_TASK'" size="mini" @tap="visit(item)">查看任务</button><text v-if="item.readAt">已读</text></view></view><text v-if="!items.length&&!error">暂无通知</text><view><button size="mini" :disabled="page===1" @tap="next(-1)">上一页</button><text>第{{ page }}页 · 共{{ total }}条</text><button size="mini" :disabled="page*10>=total" @tap="next(1)">下一页</button></view></view></view></template>
<style scoped>.inbox{margin:20rpx 0}.notice{padding:20rpx 0;border-bottom:1px solid #d7e3db}.notice>text{display:block}.time{font-size:24rpx;color:#657b6c}.notice button{display:inline-block;margin-right:12rpx}.error{color:#963f34}</style>
