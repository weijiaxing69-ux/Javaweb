<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { deleteSample, getSample } from '../../api/recognition/samples.js'

const route = useRoute()
const router = useRouter()
const sample = ref(null)
const error = ref('')

async function load() {
  error.value = ''
  try {
    sample.value = await getSample(route.params.sampleId)
  } catch (cause) {
    error.value = cause.message
  }
}

async function remove() {
  if (!window.confirm('确认删除这个样本？')) return
  try {
    await deleteSample(route.params.sampleId)
    router.push('/recognition/samples')
  } catch (cause) {
    error.value = cause.message
  }
}

onMounted(load)
</script>

<template>
  <p><RouterLink to="/recognition/samples">← 返回样本列表</RouterLink></p>
  <p v-if="error" class="error">{{ error }}</p>
  <div v-if="sample" class="detail-grid">
    <div>
      <img v-if="sample.mediaType === 'IMAGE'" class="media-preview" :src="sample.contentUrl" :alt="`样本 ${sample.sampleId}`">
      <audio v-else class="media-preview" :src="sample.contentUrl" controls preload="metadata">浏览器不支持音频播放。</audio>
    </div>
    <div>
      <h1>样本 {{ sample.sampleId }}</h1>
      <p><strong>物种：</strong>{{ sample.speciesId || '待鉴定' }}</p>
      <p><strong>媒体类型：</strong>{{ sample.mediaType }}</p>
      <p><strong>审核状态：</strong>{{ sample.reviewStatus }}</p>
      <p><strong>可见范围：</strong>{{ sample.visibility }}</p>
      <p><strong>采集时间：</strong>{{ sample.collectedAt || '未填写' }}</p>
      <p><strong>创建时间：</strong>{{ sample.createdAt }}</p>
      <div class="actions">
        <RouterLink :to="`/recognition/samples/${sample.sampleId}/edit`">编辑样本</RouterLink>
        <button class="danger" @click="remove">删除样本</button>
      </div>
    </div>
  </div>
</template>
