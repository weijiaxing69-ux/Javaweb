<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { authState } from '../../state/auth.js'
import { hasRole, isAdmin } from '../../config/navigation.js'
import { fieldwork } from '../../api/fieldwork/index.js'

const user = computed(() => authState.user)
const route = useRoute()
// 计划编辑是管理者/管理员的工作；作业人员的入口是现场执行。
const canPlan = computed(() => isAdmin(user.value) || hasRole(user.value, 'ORG_MANAGER'))
// 现场执行、提交和架次属于作业人员；管理者从验收页查看结果。
const canRun = computed(() => hasRole(user.value, 'FIELD_WORKER') && !canPlan.value)

const rows = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const status = ref('')
const method = computed(() => ['GROUND', 'DRONE'].includes(route.query.method) ? String(route.query.method) : '')
const loading = ref(true)
const error = ref('')

const STATUS = {
  DRAFT: '草稿', PENDING_ACCEPT: '待接收', PENDING_START: '待开始', RUNNING: '进行中',
  PENDING_REVIEW: '待验收', NEEDS_CORRECTION: '需补正', COMPLETED: '已完成',
  CANCELLED: '已取消', ARCHIVED: '已归档'
}
const METHOD = { GROUND: '地面走查', DRONE: '无人机巡查' }

const pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize.value)))

async function load(target = 1) {
  loading.value = true
  error.value = ''
  try {
    const query = new URLSearchParams({ page: String(target), pageSize: String(pageSize.value) })
    if (keyword.value.trim()) query.set('keyword', keyword.value.trim())
    if (status.value) query.set('status', status.value)
    if (method.value) query.set('method', method.value)
    const result = await fieldwork('/tasks?' + query)
    rows.value = result.items ?? []
    total.value = result.total ?? 0
    page.value = result.page ?? target
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

function search() { load(1) }

watch(method, () => load(1))

onMounted(() => load(1))
</script>

<template>
  <div class="wb-page">
    <header class="wb-page-head">
      <div>
        <p class="eyebrow">FIELD TASKS</p>
        <h1>{{ method === 'DRONE' ? '无人机巡查' : method === 'GROUND' ? '地面调查' : '任务' }}</h1>
        <p class="wb-page-desc">地面调查与无人机巡查是两种并列的任务执行方式；列表仍按当前登录身份的数据范围显示。</p>
      </div>
      <RouterLink class="wb-btn" to="/fieldwork/tasks">任务管理 →</RouterLink>
    </header>

    <nav class="task-module-tabs" aria-label="任务模块">
      <RouterLink to="/workbench/tasks" :class="{ active: !method }">全部任务</RouterLink>
      <RouterLink to="/workbench/tasks?method=GROUND" :class="{ active: method === 'GROUND' }">地面调查</RouterLink>
      <RouterLink to="/workbench/tasks?method=DRONE" :class="{ active: method === 'DRONE' }">无人机巡查</RouterLink>
      <RouterLink v-if="canPlan" to="/workbench/task-overview">执行概览与导出</RouterLink>
    </nav>

    <form class="filter-bar" @submit.prevent="search">
      <input v-model="keyword" placeholder="任务编号或名称" aria-label="关键词" />
      <select v-model="status" aria-label="状态筛选">
        <option value="">全部状态</option>
        <option v-for="(label, code) in STATUS" :key="code" :value="code">{{ label }}</option>
      </select>
      <button type="submit">查询</button>
      <span class="filter-total">共 {{ total }} 项</span>
    </form>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" class="wb-loading">正在读取任务…</p>

    <section v-else class="panel">
      <table class="wb-table">
        <thead><tr><th>任务编号</th><th>名称</th><th>执行方式</th><th>状态</th><th>开始时间</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id">
            <td class="mono">{{ row.taskNo }}</td>
            <td>{{ row.name }}</td>
            <td>{{ METHOD[row.method] ?? row.method }}</td>
            <td><span class="tag">{{ STATUS[row.status] ?? row.status }}</span></td>
            <td class="muted">{{ row.startsAt?.slice(0, 16).replace('T', ' ') ?? '—' }}</td>
            <td class="row-links">
              <RouterLink v-if="canPlan" :to="`/execution/tasks/${row.id}/plan`">计划</RouterLink>
              <RouterLink
                v-if="canRun && ['PENDING_START','RUNNING','NEEDS_CORRECTION'].includes(row.status)"
                :to="`/execution/tasks/${row.id}/field`"
              >现场执行</RouterLink>
              <RouterLink
                v-if="canRun && ['RUNNING','NEEDS_CORRECTION'].includes(row.status)"
                :to="`/execution/tasks/${row.id}/submission`"
              >提交成果</RouterLink>
              <RouterLink
                v-if="canPlan && ['PENDING_START','RUNNING','PENDING_REVIEW','NEEDS_CORRECTION','COMPLETED'].includes(row.status)"
                :to="`/execution/tasks/${row.id}/acceptance`"
              >执行验收</RouterLink>
              <RouterLink
                v-if="canRun && row.method === 'DRONE'"
                :to="`/execution/tasks/${row.id}/flights`"
              >无人机模块</RouterLink>
              <RouterLink :to="`/fieldwork/tasks/${row.id}`">详情</RouterLink>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="6" class="panel-empty">暂无符合条件的任务</td></tr>
        </tbody>
      </table>

      <div class="pager">
        <span>第 {{ page }} / {{ pages }} 页</span>
        <button type="button" :disabled="page <= 1" @click="load(page - 1)">上一页</button>
        <button type="button" :disabled="page >= pages" @click="load(page + 1)">下一页</button>
      </div>
    </section>
  </div>
</template>
