<script setup>
import { reactive, ref } from 'vue'
import { createSample } from '../../../../services/recognition/samples.js'
import { uploadFile } from '../../../../services/recognition/files.js'

const filePath = ref('')
const busy = ref(false)
const form = reactive({ speciesId: '', workAreaId: '', collectedAt: '', visibility: 'PRIVATE' })

function chooseFile() {
  if (typeof uni.chooseFile === 'function') {
    uni.chooseFile({
      count: 1,
      type: 'all',
      success: result => { filePath.value = result.tempFilePaths[0] }
    })
  } else {
    uni.chooseImage({
      count: 1,
      success: result => { filePath.value = result.tempFilePaths[0] }
    })
  }
}

async function save() {
  if (!filePath.value) return uni.showToast({ title: '请选择图片或音频', icon: 'none' })
  busy.value = true
  try {
    const uploaded = await uploadFile(filePath.value)
    const saved = await createSample({ fileId: uploaded.fileId, ...form })
    uni.redirectTo({ url: `/pages/modules/recognition/samples/detail?sampleId=${saved.sampleId}` })
  } catch (error) {
    uni.showToast({ title: error.message, icon: 'none' })
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <view class="page">
    <view class="title">上传并新建样本</view>
    <view class="card">
      <button @click="chooseFile">{{ filePath ? '已选择文件，重新选择' : '选择图片或音频' }}</button>
      <view class="text muted">最大 20MB，支持 JPEG/PNG/WEBP/GIF/MP3/WAV</view>
      <view class="field"><text>物种 ID</text><input v-model="form.speciesId" type="number" placeholder="待鉴定可留空" /></view>
      <view class="field"><text>作业区 ID</text><input v-model="form.workAreaId" type="number" /></view>
      <view class="field"><text>采集时间</text><input v-model="form.collectedAt" placeholder="2026-12-01T10:00:00" /></view>
      <view class="field"><text>可见范围</text><picker :range="['仅自己', '同单位', '公开（审核后）']" @change="form.visibility = ['PRIVATE', 'ORG', 'PUBLIC'][$event.detail.value]"><view>{{ form.visibility }}</view></picker></view>
      <button :disabled="busy" @click="save">{{ busy ? '提交中…' : '保存样本' }}</button>
    </view>
  </view>
</template>
