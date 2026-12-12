<script setup>
import { computed, onMounted, ref } from 'vue'
import { getLogs } from '../../api/admin/index.js'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 20
const loading = ref(true)
const error = ref('')

const pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

const RESULT = { SUCCESS: '成功', FAILURE: '失败', PARTIAL: '部分成功' }

async function load(target = 1) {
  loading.value = true
  error.value = ''
  try {
    const result = await getLogs({ page: target, pageSize })
    rows.value = result.items ?? []
    total.value = result.total ?? 0
    page.value = result.page ?? target
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

onMounted(() => load(1))
</script>

<template>
  <div class="wb-page">
    <header class="wb-page-head">
      <div>
        <p class="eyebrow">AUDIT LOG</p>
        <h1>统计与日志</h1>
        <p class="wb-page-desc">记录关键业务操作的操作者、对象、结果与时间；不保存密码、密钥和完整敏感位置。</p>
      </div>
      <RouterLink class="wb-btn ghost" to="/workbench/overview">系统概览 →</RouterLink>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" class="wb-loading">正在读取日志…</p>

    <section v-else class="panel">
      <header class="panel-head"><h2>操作日志</h2><span>共 {{ total }} 条</span></header>
      <table class="wb-table">
        <thead><tr><th>时间</th><th>操作者</th><th>身份</th><th>动作</th><th>对象</th><th>结果</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id">
            <td class="muted">{{ row.createdAt?.slice(0, 19).replace('T', ' ') ?? '—' }}</td>
            <td class="mono">{{ row.actorId }}</td>
            <td class="muted">{{ row.actorRole }}</td>
            <td>{{ row.action }}</td>
            <td class="muted">{{ row.targetType }}{{ row.targetId ? ' #' + row.targetId : '' }}</td>
            <td><span class="tag" :class="{ 'tag-off': row.result !== 'SUCCESS' }">{{ RESULT[row.result] ?? row.result }}</span></td>
          </tr>
          <tr v-if="!rows.length"><td colspan="6" class="panel-empty">暂无日志记录</td></tr>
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
