<script setup>
import { computed, onMounted, ref } from 'vue'
import { authState } from '../../state/auth.js'
import { isAdmin } from '../../config/navigation.js'
import { listQuestions, listApplications } from '../../api/community/index.js'
import { getPendingExpertApplications } from '../../api/identity/auth.js'

const user = computed(() => authState.user)
const adminMode = computed(() => isAdmin(user.value))

const tab = ref('questions')
const questions = ref([])
const applications = ref([])
const loading = ref(true)
const error = ref('')

const QUESTION_STATE = {
  UNASSIGNED: '待分配', PENDING_ACCEPT: '待接收', PROCESSING: '处理中',
  WAITING_SUPPLEMENT: '待补充', ANSWERED: '已答复', CLOSED: '已关闭'
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [questionPage, applicationPage] = await Promise.allSettled([
      listQuestions({ pageSize: 20 }),
      adminMode.value ? getPendingExpertApplications() : listApplications({ pageSize: 20 })
    ])
    if (questionPage.status === 'fulfilled') questions.value = questionPage.value?.items ?? []
    if (applicationPage.status === 'fulfilled') {
      const value = applicationPage.value
      applications.value = Array.isArray(value) ? value : (value?.items ?? [])
    }
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="wb-page">
    <header class="wb-page-head">
      <div>
        <p class="eyebrow">EXPERT COLLABORATION</p>
        <h1>{{ adminMode ? '专家协作' : '专家工作台' }}</h1>
        <p class="wb-page-desc">
          {{ adminMode ? '审核专家申请、分派问题、跟踪复核进度；专业结论必须由专家出具。' : '处理分派给你的问题，查看专业复核任务。' }}
        </p>
      </div>
      <RouterLink class="wb-btn" to="/community/expert-questions">问题中心 →</RouterLink>
    </header>

    <div class="tab-bar" role="tablist">
      <button type="button" role="tab" :aria-selected="tab === 'questions'" :class="{ active: tab === 'questions' }" @click="tab = 'questions'">问题处理</button>
      <button type="button" role="tab" :aria-selected="tab === 'applications'" :class="{ active: tab === 'applications' }" @click="tab = 'applications'">专家申请</button>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" class="wb-loading">正在读取…</p>

    <template v-else>
      <section v-if="tab === 'questions'" class="panel">
        <table class="wb-table">
          <thead><tr><th>问题</th><th>状态</th><th>提问时间</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="row in questions" :key="row.id">
              <td><RouterLink :to="`/community/expert-questions/${row.id}`">{{ row.title }}</RouterLink></td>
              <td><span class="tag">{{ QUESTION_STATE[row.status] ?? row.status }}</span></td>
              <td class="muted">{{ row.createdAt?.slice(0, 16).replace('T', ' ') ?? '—' }}</td>
              <td><RouterLink :to="`/community/expert-questions/${row.id}`">处理</RouterLink></td>
            </tr>
            <tr v-if="!questions.length"><td colspan="4" class="panel-empty">暂无需要处理的问题</td></tr>
          </tbody>
        </table>
      </section>

      <section v-else class="panel">
        <table class="wb-table">
          <thead><tr><th>申请人</th><th>方向</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="row in applications" :key="row.id">
              <td>{{ row.applicantName || row.username || row.userId }}</td>
              <td>{{ row.direction || '—' }}</td>
              <td><span class="tag">{{ row.status === 'PENDING' ? '待审核' : row.status }}</span></td>
              <td><RouterLink :to="`/community/expert-applications/${row.id}`">审核</RouterLink></td>
            </tr>
            <tr v-if="!applications.length"><td colspan="4" class="panel-empty">暂无待审核的专家申请</td></tr>
          </tbody>
        </table>
      </section>
    </template>
  </div>
</template>
