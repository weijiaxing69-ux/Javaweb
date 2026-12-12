<script setup>
import { onMounted, ref } from 'vue'
import { listContentReviews, listReports, listPendingRevisions, decideContent } from '../../api/community/index.js'

const tab = ref('reviews')
const pending = ref([])
const reviews = ref([])
const reports = ref([])
const loading = ref(true)
const error = ref('')
const notice = ref('')

const active = ref(null)          // 正在审核的帖子版本
const decision = ref('APPROVE')
const reason = ref('')
const saving = ref(false)

const CATEGORY = { NOTE: '观察笔记', SCIENCE: '科普分享', IDENTIFICATION: '求鉴定' }
const DECISION = { APPROVE: '通过', RETURN: '退回修改', OFFLINE: '下架', REJECT: '驳回' }
const REPORT_STATE = { PENDING: '待处理', RESOLVED: '已处理', REJECTED: '已驳回' }

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [pendingPage, reviewPage, reportPage] = await Promise.all([
      listPendingRevisions(),
      listContentReviews({ pageSize: 20 }),
      listReports({ pageSize: 20 })
    ])
    pending.value = pendingPage?.items ?? []
    reviews.value = reviewPage?.items ?? []
    reports.value = reportPage?.items ?? []
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

function choose(item, next) {
  active.value = item
  decision.value = next
  reason.value = ''
  notice.value = ''
}

async function submitDecision() {
  if (!active.value) return
  // 通过不需要填写意见；退回必须说明原因。
  if (decision.value !== 'APPROVE' && !reason.value.trim()) {
    error.value = '退回时需要填写审核意见'
    return
  }
  saving.value = true
  error.value = ''
  try {
    await decideContent({
      targetType: 'POST_REVISION',
      targetId: String(active.value.revisionId),
      decision: decision.value,
      reason: reason.value.trim()
    })
    notice.value = `已${DECISION[decision.value]}《${active.value.title}》`
    active.value = null
    reason.value = ''
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="wb-page">
    <header class="wb-page-head">
      <div>
        <p class="eyebrow">CONTENT REVIEW</p>
        <h1>内容审核</h1>
        <p class="wb-page-desc">
          审核对象是<b>社区帖子版本（POST_REVISION）</b>：用户发帖或修改已发布帖子后提交的内容版本，通过后公开，退回则作者修改后重新提交。
        </p>
      </div>
      <div class="head-actions">
        <RouterLink class="wb-btn ghost" to="/community/reports">举报管理</RouterLink>
        <RouterLink class="wb-btn ghost" to="/community/verifications">专业复核</RouterLink>
        <RouterLink class="wb-btn ghost" to="/community/expert-applications">专家申请审核</RouterLink>
      </div>
    </header>

    <div class="tab-bar" role="tablist">
      <button type="button" role="tab" :aria-selected="tab === 'reviews'" :class="{ active: tab === 'reviews' }" @click="tab = 'reviews'">
        待审核内容 <span class="tab-count">{{ pending.length }}</span>
      </button>
      <button type="button" role="tab" :aria-selected="tab === 'reports'" :class="{ active: tab === 'reports' }" @click="tab = 'reports'">
        举报处理 <span class="tab-count">{{ reports.length }}</span>
      </button>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" class="wb-loading">正在读取…</p>

    <template v-else>
      <section v-if="tab === 'reviews'" class="panel">
        <header class="panel-head"><h2>待审核帖子</h2><span>{{ pending.length }} 条</span></header>
        <table class="wb-table">
          <thead><tr><th>标题</th><th>作者</th><th>分类</th><th>提交时间</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="item in pending" :key="item.revisionId">
              <td><RouterLink :to="`/community/posts/${item.postId}`">{{ item.title }}</RouterLink></td>
              <td class="muted">{{ item.authorName || item.authorId }}</td>
              <td class="muted">{{ CATEGORY[item.category] ?? item.category }}</td>
              <td class="muted">{{ item.createdAt?.slice(0, 16).replace('T', ' ') ?? '—' }}</td>
              <td class="row-links">
                <button type="button" class="link-btn" @click="choose(item, 'APPROVE')">通过</button>
                <button type="button" class="link-btn danger" @click="choose(item, 'RETURN')">退回</button>
              </td>
            </tr>
            <tr v-if="!pending.length"><td colspan="5" class="panel-empty">没有待审核的帖子</td></tr>
          </tbody>
        </table>
      </section>

      <form v-if="tab === 'reviews' && active" class="form-card" @submit.prevent="submitDecision">
        <h2>{{ DECISION[decision] }}《{{ active.title }}》</h2>
        <label>
          <span>审核意见{{ decision === 'APPROVE' ? '（可选）' : '（必填）' }}</span>
          <textarea
            v-model="reason"
            rows="3"
            maxlength="1000"
            :placeholder="decision === 'APPROVE' ? '可以留空，系统会记录为“审核通过”' : '例如：缺少资料来源，请补充后重新提交'"
          />
        </label>
        <div class="row-links">
          <button type="submit" :disabled="saving">{{ saving ? '提交中…' : '确认' + DECISION[decision] }}</button>
          <button type="button" class="link-btn" @click="active = null">取消</button>
        </div>
      </form>

      <section v-if="tab === 'reviews'" class="panel">
        <header class="panel-head"><h2>审核记录</h2><span>最近 {{ reviews.length }} 条</span></header>
        <table class="wb-table">
          <thead><tr><th>对象</th><th>类型</th><th>结论</th><th>意见</th><th>时间</th></tr></thead>
          <tbody>
            <tr v-for="row in reviews" :key="row.id">
              <td>#{{ row.targetId ?? row.id }}</td>
              <td class="muted">{{ row.targetType || 'POST_REVISION' }}</td>
              <td><span class="tag">{{ DECISION[row.decision] ?? row.decision }}</span></td>
              <td class="muted">{{ row.reason || '—' }}</td>
              <td class="muted">{{ row.createdAt?.slice(0, 16).replace('T', ' ') ?? '—' }}</td>
            </tr>
            <tr v-if="!reviews.length"><td colspan="5" class="panel-empty">暂无审核记录</td></tr>
          </tbody>
        </table>
      </section>

      <section v-else class="panel">
        <table class="wb-table">
          <thead><tr><th>举报对象</th><th>原因</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="row in reports" :key="row.id">
              <td>{{ row.targetTitle || `#${row.targetId ?? row.id}` }}</td>
              <td class="muted">{{ row.reason || '—' }}</td>
              <td><span class="tag">{{ REPORT_STATE[row.status] ?? row.status }}</span></td>
              <td><RouterLink :to="`/community/reports/${row.id}`">处理</RouterLink></td>
            </tr>
            <tr v-if="!reports.length"><td colspan="4" class="panel-empty">没有待处理举报</td></tr>
          </tbody>
        </table>
      </section>
    </template>
  </div>
</template>
