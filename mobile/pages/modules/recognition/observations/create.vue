<script setup>
import { reactive, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { createObservation } from '../../../../services/recognition/observations.js'
import { listSamples } from '../../../../services/recognition/samples.js'

const samples = ref([])
const busy = ref(false)
const form = reactive({
  speciesId: '', provisionalName: '', observedAt: '', habitat: '', quantity: '',
  description: '', longitude: '', latitude: '', locationSource: 'MANUAL',
  publicRegion: '', workAreaId: '', executionId: '', siteId: '', identifyTaskId: '',
  visibility: 'PRIVATE', sampleIds: []
})

async function loadSamples() {
  try {
    const data = await listSamples({ page: 1, pageSize: 100 })
    samples.value = data.items
  } catch (error) {
    uni.showToast({ title: error.message, icon: 'none' })
  }
}

function toggleSample(id) {
  form.sampleIds = form.sampleIds.includes(id)
    ? form.sampleIds.filter(value => value !== id)
    : [...form.sampleIds, id]
}

function coordinatesValid() {
  const hasLongitude = form.longitude !== ''
  const hasLatitude = form.latitude !== ''
  if (hasLongitude !== hasLatitude) return false
  if (!hasLongitude) return true
  return Number(form.longitude) >= -180 && Number(form.longitude) <= 180
    && Number(form.latitude) >= -90 && Number(form.latitude) <= 90
}

async function save() {
  if (!coordinatesValid()) return uni.showToast({ title: '经纬度不合法', icon: 'none' })
  busy.value = true
  try {
    const saved = await createObservation({ ...form, observedAt: form.observedAt ? `${form.observedAt}:00` : '' })
    uni.redirectTo({ url: `/pages/modules/recognition/observations/detail?observationId=${saved.observationId}` })
  } catch (error) {
    uni.showToast({ title: error.message, icon: 'none' })
  } finally {
    busy.value = false
  }
}

onLoad(loadSamples)
</script>

<template>
  <view class="page">
    <view class="title">新建观察</view>
    <view class="card">
      <view class="field"><text>物种 ID</text><input v-model="form.speciesId" type="number" /></view>
      <view class="field"><text>暂定名称</text><input v-model="form.provisionalName" /></view>
      <view class="field"><text>观察时间</text><input v-model="form.observedAt" placeholder="2026-12-01T10:00" /></view>
      <view class="field"><text>生境</text><input v-model="form.habitat" /></view>
      <view class="field"><text>数量</text><input v-model="form.quantity" type="digit" /></view>
      <view class="field"><text>经度</text><input v-model="form.longitude" type="digit" /></view>
      <view class="field"><text>纬度</text><input v-model="form.latitude" type="digit" /></view>
      <view class="field"><text>位置来源</text><picker :range="['GPS', 'SYSTEM', 'MAP', 'MANUAL', 'TEST']" @change="form.locationSource = ['GPS', 'SYSTEM', 'MAP', 'MANUAL', 'TEST'][$event.detail.value]"><view>{{ form.locationSource }}</view></picker></view>
      <view class="field"><text>公开行政区</text><input v-model="form.publicRegion" /></view>
      <view class="field"><text>观察说明</text><textarea v-model="form.description" /></view>
      <view class="field"><text>可见范围</text><picker :range="['仅自己', '同单位', '公开（审核后）']" @change="form.visibility = ['PRIVATE', 'ORG', 'PUBLIC'][$event.detail.value]"><view>{{ form.visibility }}</view></picker></view>
    </view>
    <view class="card">
      <view class="text">关联样本</view>
      <view v-if="!samples.length" class="text muted">暂无样本，可填写暂定名称和说明。</view>
      <view v-for="sample in samples" :key="sample.sampleId" class="row">
        <checkbox :checked="form.sampleIds.includes(sample.sampleId)" @click="toggleSample(sample.sampleId)" />
        <text>{{ sample.sampleId }} · {{ sample.speciesId || '待鉴定' }} · {{ sample.mediaType }}</text>
      </view>
    </view>
    <button :disabled="busy" @click="save">{{ busy ? '保存中…' : '保存草稿' }}</button>
  </view>
</template>
