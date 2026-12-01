<script setup>
import { reactive, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getSample, updateSample } from '../../../../services/recognition/samples.js'

const sampleId = ref('')
const busy = ref(false)
const form = reactive({ speciesId: '', workAreaId: '', collectedAt: '', visibility: 'PRIVATE' })

async function load(id) {
  sampleId.value = id
  try {
    const item = await getSample(id)
    form.speciesId = item.speciesId || ''
    form.workAreaId = item.workAreaId || ''
    form.collectedAt = item.collectedAt || ''
    form.visibility = item.visibility
  } catch (error) {
    uni.showToast({ title: error.message, icon: 'none' })
  }
}

async function save() {
  busy.value = true
  try {
    const saved = await updateSample(sampleId.value, form)
    uni.redirectTo({ url: `/pages/modules/recognition/samples/detail?sampleId=${saved.sampleId}` })
  } catch (error) {
    uni.showToast({ title: error.message, icon: 'none' })
  } finally {
    busy.value = false
  }
}

onLoad(options => load(options.sampleId))
</script>

<template>
  <view class="page">
    <view class="title">编辑样本 {{ sampleId }}</view>
    <view class="card">
      <view class="field"><text>物种 ID</text><input v-model="form.speciesId" type="number" placeholder="待鉴定可留空" /></view>
      <view class="field"><text>作业区 ID</text><input v-model="form.workAreaId" type="number" /></view>
      <view class="field"><text>采集时间</text><input v-model="form.collectedAt" placeholder="2026-12-01T10:00:00" /></view>
      <view class="field"><text>可见范围</text><picker :range="['仅自己', '同单位', '公开（审核后）']" @change="form.visibility = ['PRIVATE', 'ORG', 'PUBLIC'][$event.detail.value]"><view>{{ form.visibility }}</view></picker></view>
      <button :disabled="busy" @click="save">{{ busy ? '保存中…' : '保存修改' }}</button>
    </view>
  </view>
</template>
