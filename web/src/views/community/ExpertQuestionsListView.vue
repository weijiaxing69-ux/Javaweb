<script setup>
import { ref, computed, onMounted } from 'vue'
import { listQuestions, createQuestion, assignQuestion, acceptQuestion, rejectQuestion, addMessage, listExperts, batchDelete } from '../../api/community'

const items = ref([])
const experts = ref([])
const total = ref(0)
const page = ref(1)
const status = ref('')
const loading = ref(false)
const showCreate = ref(false)
const form = ref({ title: '', background: '' })
// 分派弹窗
const showAssign = ref(false)
const assignQuestionId = ref(null)
const assignExpertId = ref(null)
const selectedIds = ref([])
const allSelected = computed(() => items.value.length > 0 && selectedIds.value.length === items.value.length)

function toggleSelect(id) {
  const i = selectedIds.value.indexOf(id)
  if (i >= 0) selectedIds.value.splice(i, 1)
  else selectedIds.value.push(id)
}
function toggleAll() {
  selectedIds.value = allSelected.value ? [] : items.value.map(q => q.id)
}
async function doBatchDelete() {
  if (!selectedIds.value.length) return
  if (!confirm(`确定删除选中的 ${selectedIds.value.length} 条问题？`)) return
  try {
    const res = await batchDelete('expert-questions', selectedIds.value)
    alert(`删除成功 ${res.successCount} 条${res.failures && res.failures.length ? `，失败 ${res.failures.length} 条` : ''}`)
    selectedIds.value = []
    load()
  } catch (e) { alert(e.message) }
}

async function load() {
  loading.value = true
  selectedIds.value = [] // 切页/筛选后清空选择（任务书统一规范）
  try {
    const query = { page: page.value }
    if (status.value) query.status = status.value
    const data = await listQuestions(query)
    items.value = data.items
    total.value = data.total
  } finally { loading.value = false }
}

async function loadExperts() {
  experts.value = (await listExperts({ pageSize: 100 })).items
}

async function submit() {
  if (!form.value.title.trim()) return alert('请填写标题')
  await createQuestion(form.value)
  showCreate.value = false
  form.value = { title: '', background: '' }
  load()
}

async function doAssign() {
  await assignQuestion(assignQuestionId.value, { expertProfileId: assignExpertId.value })
  showAssign.value = false
  load()
}

async function reply(id) {
  const content = prompt('输入答复内容')
  if (content) { await addMessage(id, { messageType: 'REPLY', content }); load() }
}

onMounted(() => { load(); loadExperts() })
</script>

<template>
  <div class="questions">
    <div class="toolbar">
      <select v-model="status" @change="page=1;load()">
        <option value="">全部状态</option>
        <option value="UNASSIGNED">待分配</option>
        <option value="PENDING_ACCEPT">待接收</option>
        <option value="PROCESSING">处理中</option>
        <option value="WAITING_SUPPLEMENT">待补充</option>
        <option value="ANSWERED">已答复</option>
        <option value="CLOSED">已关闭</option>
      </select>
      <button class="primary" @click="showCreate=true">我要提问</button>
    </div>
    <div v-if="items.length" class="batch-bar">
      <label><input type="checkbox" :checked="allSelected" @change="toggleAll" /> 全选</label>
      <button v-if="selectedIds.length" class="danger" @click="doBatchDelete">批量删除({{ selectedIds.length }})</button>
    </div>

    <div v-if="items.length===0" class="empty">暂无问题</div>
    <div v-else class="list">
      <div v-for="q in items" :key="q.id" class="card" :class="{ selected: selectedIds.includes(q.id) }">
        <div class="row">
          <input type="checkbox" :checked="selectedIds.includes(q.id)" @click.stop="toggleSelect(q.id)" />
          <div class="title" @click="$router.push(`/community/expert-questions/${q.id}`)">{{ q.title }}</div>
        </div>
        <div class="meta"><span class="status">{{ q.status }}</span></div>
        <div class="ops">
          <button v-if="q.status==='UNASSIGNED'" @click="assignQuestionId=q.id;showAssign=true">分派</button>
          <button v-if="q.status==='PENDING_ACCEPT'" @click="acceptQuestion(q.id);load()">接收</button>
          <button v-if="q.status==='PENDING_ACCEPT'" @click="rejectQuestion(q.id);load()">拒收</button>
          <button v-if="q.status==='PROCESSING'||q.status==='WAITING_SUPPLEMENT'" @click="reply(q.id)">答复</button>
        </div>
      </div>
    </div>

    <div class="pager">
      <span>共 {{ total }} 条</span>
      <button :disabled="page<=1" @click="page--;load()">上一页</button>
      <button :disabled="page*20>=total" @click="page++;load()">下一页</button>
    </div>

    <div v-if="showCreate" class="modal">
      <div class="modal-box">
        <h3>提交问题</h3>
        <input v-model="form.title" placeholder="标题" />
        <textarea v-model="form.background" placeholder="背景描述" rows="5"></textarea>
        <div class="actions">
          <button @click="showCreate=false">取消</button>
          <button class="primary" @click="submit">提交</button>
        </div>
      </div>
    </div>

    <div v-if="showAssign" class="modal">
      <div class="modal-box">
        <h3>分派给专家</h3>
        <select v-model="assignExpertId">
          <option v-for="e in experts" :key="e.id" :value="e.id">{{ e.displayName }}（{{ e.direction }}）</option>
        </select>
        <div class="actions">
          <button @click="showAssign=false">取消</button>
          <button class="primary" @click="doAssign">确认分派</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.questions { padding: 16px; }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; }
button { padding: 6px 12px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
.batch-bar { display: flex; gap: 16px; align-items: center; margin-bottom: 8px; font-size: 13px; color: #555; }
button.danger { background: #fff; color: #e53935; border: 1px solid #e53935; border-radius: 4px; }
.pager { display: flex; gap: 8px; align-items: center; margin-top: 12px; }
.list { display: flex; flex-direction: column; gap: 8px; }
.card { border: 1px solid #ddd; border-radius: 6px; padding: 12px; }
.card.selected { border-color: #2b7a4b; background: #f0f7f1; }
.row { display: flex; gap: 8px; align-items: center; }
.title { font-weight: 600; margin-bottom: 6px; cursor: pointer; }
.meta { margin-bottom: 8px; }
.status { color: #888; font-size: 13px; }
.ops { display: flex; gap: 8px; }
.empty { color: #999; padding: 24px; text-align: center; }
.modal { position: fixed; inset: 0; background: rgba(0,0,0,.4); display: flex; align-items: center; justify-content: center; }
.modal-box { background: #fff; padding: 20px; border-radius: 8px; width: 480px; display: flex; flex-direction: column; gap: 10px; }
.modal-box input, .modal-box select, .modal-box textarea { padding: 8px; }
.actions { display: flex; justify-content: flex-end; gap: 8px; }
</style>
