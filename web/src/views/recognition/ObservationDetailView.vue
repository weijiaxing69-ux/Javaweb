<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getSample } from '../../api/recognition/samples.js'
import { deleteObservation, getObservation, submitObservation } from '../../api/recognition/observations.js'

const route = useRoute()
const router = useRouter()
const observation = ref(null)
const samples = ref([])
const error = ref('')
const busy = ref(false)
const editable = () => ['DRAFT', 'RETURNED'].includes(observation.value?.status)

async function load() {
  error.value = ''
  try {
    observation.value = await getObservation(route.params.observationId)
    samples.value = await Promise.all(observation.value.sampleIds.map(getSample))
  } catch (cause) {
    error.value = cause.message
  }
}

async function submit() {
  if (!window.confirm('提交后普通编辑将被锁定，确认提交？')) return
  busy.value = true
  try {
    observation.value = await submitObservation(route.params.observationId)
  } catch (cause) {
    error.value = cause.message
  } finally {
    busy.value = false
  }
}

async function remove() {
  if (!window.confirm('确认删除这条观察草稿？')) return
  try {
    await deleteObservation(route.params.observationId)
    router.push('/recognition/observations')
  } catch (cause) {
    error.value = cause.message
  }
}

onMounted(load)
</script>

<template>
  <p><RouterLink to="/recognition/observations">← 返回观察列表</RouterLink></p>
  <p v-if="error" class="error">{{ error }}</p>
  <div v-if="observation">
    <h1>观察 {{ observation.observationId }}</h1>
    <p><span class="status">{{ observation.status }}</span> · {{ observation.visibility }}</p>
    <section>
      <h2>观察信息</h2>
      <p><strong>物种 ID：</strong>{{ observation.speciesId || '待鉴定' }}</p>
      <p><strong>暂定名称：</strong>{{ observation.provisionalName || '未填写' }}</p>
      <p><strong>观察时间：</strong>{{ observation.observedAt }}</p>
      <p><strong>生境：</strong>{{ observation.habitat }}</p>
      <p><strong>数量：</strong>{{ observation.quantity ?? '未知' }}</p>
      <p><strong>说明：</strong>{{ observation.description || '未填写' }}</p>
      <p><strong>位置：</strong>{{ observation.longitude ?? '未记录' }} {{ observation.latitude ?? '' }}（{{ observation.locationSource }}）</p>
    </section>
    <section>
      <h2>关联样本（{{ samples.length }}）</h2>
      <div v-if="!samples.length" class="empty">未关联样本</div>
      <div v-else class="entry-grid">
        <RouterLink v-for="sample in samples" :key="sample.sampleId" class="entry-card" :to="`/recognition/samples/${sample.sampleId}`">
          <img v-if="sample.mediaType === 'IMAGE'" class="media-preview" :src="sample.contentUrl" :alt="`样本 ${sample.sampleId}`">
          <audio v-else :src="sample.contentUrl" controls></audio>
          <strong>样本 {{ sample.sampleId }}</strong>
          <span>{{ sample.speciesId || '待鉴定' }} · {{ sample.mediaType }}</span>
        </RouterLink>
      </div>
    </section>
    <div v-if="editable()" class="actions">
      <RouterLink :to="`/recognition/observations/${observation.observationId}/edit`">编辑</RouterLink>
      <button :disabled="busy" @click="submit">{{ busy ? '提交中…' : '提交观察' }}</button>
      <button class="danger" @click="remove">删除草稿</button>
    </div>
  </div>
</template>
