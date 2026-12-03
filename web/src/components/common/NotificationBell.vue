<script setup>
import { ref,onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { fieldwork,write } from '../../api/fieldwork/index.js'
const router=useRouter(),open=ref(false),items=ref([]),unread=ref(0),error=ref('')
async function refresh(){try{const result=await fieldwork('/api/identity/notifications?unread=true&pageSize=5');items.value=result.items;unread.value=result.unreadCount;error.value=''}catch(e){error.value=e.message}}
async function show(){open.value=!open.value;if(open.value)await refresh()}
async function read(item,navigate=false){try{await write('/api/identity/notifications/'+item.id+'/read','POST',{});await refresh();if(navigate&&item.targetType==='FIELD_TASK'){open.value=false;router.push('/fieldwork/tasks/'+item.targetId)}}catch(e){error.value=e.message}}
onMounted(refresh)
</script>
<template><div class="notification-bell"><button class="secondary" @click="show">通知{{ unread?'（'+unread+'）':'' }}</button><div v-if="open" class="notification-popover"><strong>未读提醒</strong><p v-if="error" role="alert">{{ error }}</p><p v-if="!items.length&&!error">暂无未读提醒</p><article v-for="item of items" :key="item.id"><p>{{ item.content }}</p><small>{{ item.createdAt?.replace('T',' ').slice(0,19) }}</small><div class="toolbar"><button class="secondary" @click="read(item)">标为已读</button><button v-if="item.targetType==='FIELD_TASK'" class="secondary" @click="read(item,true)">查看任务</button></div></article><p v-if="unread>5" class="hint">显示最近5条，处理后自动显示下一条。</p></div></div></template>
<style scoped>.notification-bell{position:relative}.notification-popover{position:absolute;right:0;top:48px;width:min(360px,85vw);background:white;border:1px solid #c3d4c8;box-shadow:0 10px 30px #173a2922;border-radius:8px;padding:18px;z-index:10;max-height:65vh;overflow:auto}.notification-popover article{border-bottom:1px solid #dce5df;padding:8px 0}.notification-popover article p{margin:4px 0;white-space:normal}.notification-popover small{color:#687e6e}</style>
