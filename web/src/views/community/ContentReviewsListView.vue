<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { onMounted, ref } from 'vue'
import { listContentReviews, listPendingRevisions, decideContent } from '../../api/community'

const pending = ref([])
const history = ref([])
const total = ref(0)
const loading = ref(true)
const error = ref('')
const notice = ref('')

const active = ref(null)          // 当前正在处理的待审核版本
const decision = ref('APPROVE')
const reason = ref('')
const saving = ref(false)

const DECISION_LABEL = { APPROVE: '通过', RETURN: '退回修改', OFFLINE: '下架', REJECT: '驳回' }

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [pendingResult, historyResult] = await Promise.all([
      listPendingRevisions(),
      listContentReviews({ pageSize: 20 })
    ])
    pending.value = pendingResult.items ?? []
    history.value = historyResult.items ?? []
    total.value = historyResult.total ?? 0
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

function cancel() {
  active.value = null
  reason.value = ''
}

async function submitDecision() {
  if (!active.value) return
  // 通过不需要填写意见；退回时必须有原因。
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
    notice.value = `已${DECISION_LABEL[decision.value]}《${active.value.title}》`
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
  <div class="page-narrow">
    <BackLink to="/community" label="返回社区" />
    <header class="page-head">
      <p class="eyebrow">CONTENT REVIEW</p>
      <h1>内容审核</h1>
      <p class="page-desc">帖子提交后进入待审核；通过后公开，退回时作者可查看原因并修改重新提交。</p>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" class="wb-loading">正在读取…</p>

    <template v-else>
      <section class="panel">
        <header class="panel-head"><h2>待审核帖子</h2><span>{{ pending.length }} 条</span></header>
        <table class="wb-table">
          <thead><tr><th>标题</th><th>作者</th><th>分类</th><th>提交时间</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="item in pending" :key="item.revisionId">
              <td><RouterLink :to="`/community/posts/${item.postId}`">{{ item.title }}</RouterLink></td>
              <td class="muted">{{ item.authorName || item.authorId }}</td>
              <td class="muted">{{ { NOTE: '观察笔记', SCIENCE: '科普分享', IDENTIFICATION: '求鉴定' }[item.category] ?? item.category }}</td>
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

      <form v-if="active" class="form-card" @submit.prevent="submitDecision">
        <h2>{{ DECISION_LABEL[decision] }}《{{ active.title }}》</h2>
        <label>
          <span>审核意见{{ decision === 'APPROVE' ? '（可选）' : '（必填）' }}</span>
          <textarea
            v-model="reason"
            rows="3"
            maxlength="1000"
            :placeholder="decision === 'APPROVE' ? '可以留空，系统会记录为“审核通过”' : '例如：缺少资料来源，请补充后重新提交'"
          ></textarea>
        </label>
        <div class="row-links">
          <button type="submit" :disabled="saving">{{ saving ? '提交中…' : '确认' + DECISION_LABEL[decision] }}</button>
          <button type="button" class="link-btn" @click="cancel">取消</button>
        </div>
      </form>

      <section class="panel">
        <header class="panel-head"><h2>审核记录</h2><span>共 {{ total }} 条</span></header>
        <table class="wb-table">
          <thead><tr><th>对象</th><th>结论</th><th>意见</th><th>时间</th></tr></thead>
          <tbody>
            <tr v-for="row in history" :key="row.id">
              <td>{{ row.targetType }} #{{ row.targetId }}</td>
              <td><span class="tag">{{ DECISION_LABEL[row.decision] ?? row.decision }}</span></td>
              <td class="muted">{{ row.reason }}</td>
              <td class="muted">{{ row.createdAt?.slice(0, 16).replace('T', ' ') ?? '—' }}</td>
            </tr>
            <tr v-if="!history.length"><td colspan="4" class="panel-empty">暂无审核记录</td></tr>
          </tbody>
        </table>
      </section>
    </template>
  </div>
</template>
