<script setup>
import {ref} from 'vue'
import {onLoad,onShow} from '@dcloudio/uni-app'
import ResourcePage from '../../../../components/fieldwork/ResourcePage.vue'
const workAreaId=ref(''),projectId=ref(''),id=ref(''),page=ref(null),ready=ref(false)
onLoad(query=>{id.value=query.id||'';workAreaId.value=query.workAreaId||'';projectId.value=query.projectId||'';ready.value=true})
onShow(()=>page.value?.refresh())
</script>
<template><ResourcePage v-if="ready" ref="page" resource="organizations" action="detail" :id="id" :work-area-id="workAreaId" :project-id="projectId"/></template>
