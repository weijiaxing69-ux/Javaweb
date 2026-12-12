<script setup>
import { onMounted, ref } from 'vue'
import { getRecentRecognitionTasks } from '../../api/recognition/recognition.js'
import { listObservations } from '../../api/recognition/observations.js'
import { listSamples } from '../../api/recognition/samples.js'

const tab = ref('recognition')
const tasks = ref([])
const observations = ref([])
const samples = ref([])
const loading = ref(true)
const error = ref('')

const STATE = {
  PENDING: '待处理', RUNNING: '处理中', SUCCEEDED: '成功', SUCCESS: '成功', FAILED: '失败',
  DRAFT: '草稿', SUBMITTED: '已提交', NEEDS_CORRECTION: '需补正', APPROVED: '已通过'
}

onMounted(async () => {
  try {
    const [taskList, observationPage, samplePage] = await Promise.allSettled([
      getRecentRecognitionTasks(),
      listObservations({ pageSize: 10 }),
      listSamples({ pageSize: 10 })
    ])
    if (taskList.status === 'fulfilled') tasks.value = Array.isArray(taskList.value) ? taskList.value : (taskList.value?.items ?? [])
    if (observationPage.status === 'fulfilled') observations.value = observationPage.value?.items ?? []
    if (samplePage.status === 'fulfilled') samples.value = samplePage.value?.items ?? []
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="page-narrow">
    <header class="page-head">
      <p class="eyebrow">MY RECORDS</p>
      <h1>我的记录</h1>
      <p class="page-desc">只展示当前账号提交的识别任务、观察记录与样本。</p>
    </header>

    <div class="tab-bar" role="tablist">
      <button type="button" role="tab" :aria-selected="tab === 'recognition'" :class="{ active: tab === 'recognition' }" @click="tab = 'recognition'">识别记录</button>
      <button type="button" role="tab" :aria-selected="tab === 'observations'" :class="{ active: tab === 'observations' }" @click="tab = 'observations'">观察记录</button>
      <button type="button" role="tab" :aria-selected="tab === 'samples'" :class="{ active: tab === 'samples' }" @click="tab = 'samples'">样本</button>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" class="wb-loading">正在读取…</p>

    <template v-else>
      <section v-if="tab === 'recognition'" class="panel">
        <table class="wb-table">
          <thead><tr><th>类型</th><th>状态</th><th>提交时间</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="row in tasks" :key="row.id">
              <td>{{ row.type === 'AUDIO' ? '声音识别' : '图片识别' }}</td>
              <td><span class="tag">{{ STATE[row.status] ?? row.status }}</span></td>
              <td class="muted">{{ (row.createdAt || row.requestedAt)?.slice(0, 16).replace('T', ' ') ?? '—' }}</td>
              <td><RouterLink :to="`/zhitu`">再次识别</RouterLink></td>
            </tr>
            <tr v-if="!tasks.length"><td colspan="4" class="panel-empty">还没有识别记录，去「知图」上传一张图片试试。</td></tr>
          </tbody>
        </table>
      </section>

      <section v-else-if="tab === 'observations'" class="panel">
        <table class="wb-table">
          <thead><tr><th>日期</th><th>暂定名</th><th>数量</th><th>状态</th></tr></thead>
          <tbody>
            <tr v-for="row in observations" :key="row.id">
              <td class="muted">{{ row.observedOn || row.date || '—' }}</td>
              <td>{{ row.tentativeName || row.tentative_name || '待鉴定' }}</td>
              <td>{{ row.quantity ?? '—' }}</td>
              <td><span class="tag">{{ STATE[row.status] ?? row.status }}</span></td>
            </tr>
            <tr v-if="!observations.length"><td colspan="4" class="panel-empty">暂无观察记录</td></tr>
          </tbody>
        </table>
      </section>

      <section v-else class="panel">
        <table class="wb-table">
          <thead><tr><th>编号</th><th>介质</th><th>物种</th><th>状态</th></tr></thead>
          <tbody>
            <tr v-for="row in samples" :key="row.id">
              <td class="mono">#{{ row.id }}</td>
              <td>{{ row.mediaType === 'AUDIO' ? '音频' : '图像' }}</td>
              <td>{{ row.speciesName || '待鉴定' }}</td>
              <td><span class="tag">{{ STATE[row.reviewStatus] ?? row.reviewStatus ?? '—' }}</span></td>
            </tr>
            <tr v-if="!samples.length"><td colspan="4" class="panel-empty">暂无样本</td></tr>
          </tbody>
        </table>
      </section>
    </template>
  </div>
</template>
