<script setup>
import { ref, onMounted } from 'vue'
import { listContentReviews, decideContent, listPosts } from '../../api/community'

const items = ref([])
const pendingPosts = ref([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const showDecide = ref(false)
const decideForm = ref({ targetType: 'POST_REVISION', targetId: '', decision: 'APPROVE', reason: '' })

async function load() {
  loading.value = true
  try {
    const data = await listContentReviews({ page: page.value })
    items.value = data.items
    total.value = data.total
  } finally { loading.value = false }
}

async function loadPending() {
  // 拉取待审核帖子（POST 状态 PENDING），供管理员选择审核
  try {
    const data = await listPosts({ pageSize: 100 })
    pendingPosts.value = data.items.filter(p => p.status === 'PENDING' || p.status === 'RETURNED')
  } catch (e) { alert(e.message) }
}

async function submitDecide() {
  if (!decideForm.value.targetId) return alert('请选择审核对象')
  if (!decideForm.value.reason.trim()) return alert('请填写审核意见')
  try {
    await decideContent(decideForm.value)
  } catch (e) { return alert(e.message) }
  showDecide.value = false
  decideForm.value = { targetType: 'POST_REVISION', targetId: '', decision: 'APPROVE', reason: '' }
  load(); loadPending()
}

onMounted(() => { load(); loadPending() })
</script>

<template>
  <div class="reviews">
    <div class="toolbar">
      <button class="primary" @click="showDecide=true">内容审核</button>
    </div>

    <div v-if="loading" class="empty">加载中…</div>
    <div v-else-if="items.length===0" class="empty">暂无审核记录</div>
    <div v-else class="list">
      <div v-for="r in items" :key="r.id" class="card">
        <div class="line">
          <span class="tag">{{ r.targetType }}</span>
          <span>对象 #{{ r.targetId }}</span>
          <span class="decision">{{ r.decision }}</span>
        </div>
        <div class="reason">{{ r.reason }}</div>
      </div>
    </div>

    <div class="pager">
      <span>共 {{ total }} 条</span>
      <button :disabled="page<=1" @click="page--;load()">上一页</button>
      <button :disabled="page*20>=total" @click="page++;load()">下一页</button>
    </div>

    <div v-if="showDecide" class="modal">
      <div class="modal-box">
        <h3>内容审核</h3>
        <label>审核对象（帖子版本）</label>
        <select v-model="decideForm.targetType">
          <option value="POST_REVISION">帖子版本</option>
          <option value="ARTICLE">科普文章</option>
          <option value="SPECIES">物种</option>
          <option value="SAMPLE">样本</option>
        </select>
        <label>对象编号（帖子版本请填帖子 id 对应的最新版本 id）</label>
        <input v-model="decideForm.targetId" placeholder="targetId" />
        <label>审核决定</label>
        <select v-model="decideForm.decision">
          <option value="APPROVE">通过</option>
          <option value="RETURN">退回修改</option>
          <option value="REJECT">驳回</option>
          <option value="OFFLINE">下架</option>
        </select>
        <label>审核意见</label>
        <textarea v-model="decideForm.reason" rows="4" placeholder="审核意见"></textarea>
        <div class="actions">
          <button @click="showDecide=false">取消</button>
          <button class="primary" @click="submitDecide">提交审核</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.reviews { padding: 16px; }
.toolbar { margin-bottom: 12px; }
.list { display: flex; flex-direction: column; gap: 8px; }
.card { border: 1px solid #ddd; border-radius: 6px; padding: 12px; }
.line { display: flex; gap: 12px; align-items: center; margin-bottom: 6px; }
.tag { background: #e8f5e9; color: #2b7a4b; padding: 1px 6px; border-radius: 3px; font-size: 12px; }
.decision { color: #b8860b; }
.reason { color: #666; }
button { padding: 6px 12px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
.empty { color: #999; padding: 24px; text-align: center; }
.pager { display: flex; gap: 8px; align-items: center; margin-top: 12px; }
.modal { position: fixed; inset: 0; background: rgba(0,0,0,.4); display: flex; align-items: center; justify-content: center; }
.modal-box { background: #fff; padding: 20px; border-radius: 8px; width: 480px; display: flex; flex-direction: column; gap: 10px; }
.modal-box input, .modal-box select, .modal-box textarea { padding: 8px; }
.actions { display: flex; justify-content: flex-end; gap: 8px; }
</style>
