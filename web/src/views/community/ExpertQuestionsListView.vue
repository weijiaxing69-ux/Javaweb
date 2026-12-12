<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { listQuestions, createQuestion, assignQuestion, acceptQuestion, rejectQuestion, addMessage, listExperts, batchDelete } from '../../api/community'
import { authState } from '../../state/auth.js'
import { hasRole, isAdmin } from '../../config/navigation.js'
import BackLink from '../../components/common/BackLink.vue'

const STATUS = {
  UNASSIGNED: '待分配', PENDING_ACCEPT: '待接收', PROCESSING: '处理中',
  WAITING_SUPPLEMENT: '待补充', ANSWERED: '已答复', CLOSED: '已关闭'
}

const user = computed(() => authState.user)
const canAssign = computed(() => isAdmin(user.value))
const isExpert = computed(() => hasRole(user.value, 'EXPERT'))

const items = ref([])
const experts = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 20
const status = ref('')
const loading = ref(true)
const error = ref('')
const notice = ref('')

const selectedIds = ref([])
const allSelected = computed(() => items.value.length > 0 && selectedIds.value.length === items.value.length)

const showCreate = ref(false)
const form = reactive({ title: '', background: '' })
const saving = ref(false)

const showAssign = ref(false)
const assignQuestionId = ref(null)
const assignExpertId = ref('')

const replyTarget = ref(null)
const replyText = ref('')
const replying = ref(false)

const pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

async function load(target = page.value) {
  loading.value = true
  error.value = ''
  selectedIds.value = []
  try {
    const query = { page: String(target), pageSize: String(pageSize) }
    if (status.value) query.status = status.value
    const result = await listQuestions(query)
    items.value = result.items ?? []
    total.value = result.total ?? 0
    page.value = result.page ?? target
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

async function loadExperts() {
  if (!canAssign.value) return
  try {
    const result = await listExperts({ pageSize: 100 })
    experts.value = result.items ?? []
  } catch {
    experts.value = []
  }
}

function toggleSelect(id) {
  const index = selectedIds.value.indexOf(id)
  if (index >= 0) selectedIds.value.splice(index, 1)
  else selectedIds.value.push(id)
}
function toggleAll() {
  selectedIds.value = allSelected.value ? [] : items.value.map(item => item.id)
}

async function submitQuestion() {
  error.value = ''
  if (!form.title.trim()) { error.value = '请填写问题标题'; return }
  saving.value = true
  try {
    await createQuestion({ title: form.title.trim(), background: form.background.trim() })
    showCreate.value = false
    form.title = ''
    form.background = ''
    notice.value = '问题已提交，等待管理员分派'
    await load(1)
  } catch (exception) {
    error.value = exception.message
  } finally {
    saving.value = false
  }
}

function openAssign(item) {
  assignQuestionId.value = item.id
  assignExpertId.value = experts.value[0]?.id ?? ''
  showAssign.value = true
}

async function doAssign() {
  if (!assignExpertId.value) { error.value = '请选择要分派的专家'; return }
  error.value = ''
  try {
    await assignQuestion(assignQuestionId.value, { expertProfileId: assignExpertId.value })
    showAssign.value = false
    notice.value = '已分派，等待专家接收'
    await load()
  } catch (exception) {
    error.value = exception.message
  }
}

async function accept(item) {
  error.value = ''
  try {
    await acceptQuestion(item.id)
    notice.value = '已接收问题'
    await load()
  } catch (exception) {
    error.value = exception.message
  }
}

async function reject(item) {
  if (!confirm('确认拒收该问题？问题会退回待分配。')) return
  error.value = ''
  try {
    await rejectQuestion(item.id)
    notice.value = '已拒收，问题退回待分配'
    await load()
  } catch (exception) {
    error.value = exception.message
  }
}

function openReply(item) {
  replyTarget.value = item
  replyText.value = ''
  error.value = ''
}

async function submitReply() {
  if (!replyTarget.value || !replyText.value.trim()) return
  replying.value = true
  error.value = ''
  try {
    await addMessage(replyTarget.value.id, { messageType: 'REPLY', content: replyText.value.trim() })
    notice.value = '答复已提交'
    replyTarget.value = null
    replyText.value = ''
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    replying.value = false
  }
}

async function doBatchDelete() {
  if (!selectedIds.value.length) return
  if (!confirm(`确定删除选中的 ${selectedIds.value.length} 条问题？`)) return
  error.value = ''
  try {
    const result = await batchDelete('expert-questions', selectedIds.value)
    const failed = result.failures?.length ?? 0
    notice.value = `成功删除 ${result.successCount} 条${failed ? `，失败 ${failed} 条` : ''}`
    await load()
  } catch (exception) {
    error.value = exception.message
  }
}

function expertLabel(item) {
  if (!item.assignedExpertId) return null
  const name = item.expertName ? item.expertName : `专家 #${item.assignedExpertId}`
  return item.expertDirection ? `${name}（${item.expertDirection}）` : name
}

function acceptance(item) {
  if (item.status === 'PENDING_ACCEPT') return '尚未接受'
  if (['PROCESSING', 'WAITING_SUPPLEMENT', 'ANSWERED', 'CLOSED'].includes(item.status)) return '已接受'
  return null
}

onMounted(() => { load(1); loadExperts() })
</script>

<template>
  <div class="page-narrow">
    <BackLink to="/community" label="返回社区" />

    <header class="page-head">
      <p class="eyebrow">EXPERT Q&amp;A</p>
      <h1>专家问答</h1>
      <p class="page-desc">提交观察中的疑问，由管理员分派给认证专家受理；已答复并公开的问题所有人都可以浏览。</p>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <form class="filter-bar" @submit.prevent="load(1)">
      <select v-model="status" aria-label="状态筛选" @change="load(1)">
        <option value="">全部状态</option>
        <option v-for="(label, code) in STATUS" :key="code" :value="code">{{ label }}</option>
      </select>
      <button type="submit">查询</button>
      <button v-if="user" type="button" class="wb-btn" @click="showCreate = true">我要提问</button>
      <RouterLink v-else class="wb-btn" :to="{ path: '/login', query: { redirect: '/community/expert-questions' } }">登录后提问</RouterLink>
      <span class="filter-total">共 {{ total }} 条</span>
    </form>

    <p v-if="loading" class="wb-loading">正在读取问题…</p>

    <section v-else class="panel">
      <div v-if="canAssign" class="list-toolbar">
        <label class="filter-check"><input type="checkbox" :checked="allSelected" @change="toggleAll" /> 全选本页</label>
        <button type="button" class="link-btn danger" :disabled="!selectedIds.length" @click="doBatchDelete">
          批量删除（{{ selectedIds.length }}）
        </button>
      </div>

      <ul class="post-list">
        <li v-for="item in items" :key="item.id" class="post-item">
          <input v-if="canAssign" type="checkbox" :checked="selectedIds.includes(item.id)" aria-label="选择问题" @change="toggleSelect(item.id)" />
          <div class="post-main">
            <RouterLink class="post-title" :to="`/community/expert-questions/${item.id}`">{{ item.title }}</RouterLink>
            <div class="post-meta">
              <span class="tag" :class="{ 'tag-off': ['UNASSIGNED', 'CLOSED'].includes(item.status) }">{{ STATUS[item.status] ?? item.status }}</span>
              <span v-if="expertLabel(item)">受理专家：{{ expertLabel(item) }}</span>
              <span v-if="acceptance(item) && item.involved" class="tag">{{ acceptance(item) }}</span>
              <span v-if="item.isPublic" class="tag">已公开</span>
              <span v-if="item.reopenRequested && item.involved" class="tag tag-warn">重开申请中</span>
            </div>
          </div>
          <div class="post-actions">
            <button v-if="canAssign && item.status === 'UNASSIGNED'" type="button" class="link-btn" @click="openAssign(item)">分派</button>
            <template v-if="isExpert && item.status === 'PENDING_ACCEPT'">
              <button type="button" class="link-btn" @click="accept(item)">接收</button>
              <button type="button" class="link-btn danger" @click="reject(item)">拒收</button>
            </template>
            <button v-if="isExpert && ['PROCESSING', 'WAITING_SUPPLEMENT'].includes(item.status)" type="button" class="link-btn" @click="openReply(item)">答复</button>
            <RouterLink :to="`/community/expert-questions/${item.id}`">查看</RouterLink>
          </div>
        </li>
        <li v-if="!items.length" class="panel-empty">暂无符合条件的问题</li>
      </ul>

      <div class="pager">
        <span>共 {{ total }} 条 · 第 {{ page }} / {{ pages }} 页</span>
        <button type="button" :disabled="page <= 1" @click="load(page - 1)">上一页</button>
        <button type="button" :disabled="page >= pages" @click="load(page + 1)">下一页</button>
      </div>
    </section>

    <!-- 提问 -->
    <form v-if="showCreate" class="form-card" @submit.prevent="submitQuestion">
      <h2>提交新的专家问题</h2>
      <label><span>问题标题</span><input v-model="form.title" maxlength="200" required placeholder="例如：这株林下蕨类如何鉴定" /></label>
      <label><span>问题背景</span><textarea v-model="form.background" rows="5" maxlength="5000" placeholder="说明观察地点、时间与已掌握的信息，便于专家判断" /></label>
      <div class="row-links">
        <button type="submit" :disabled="saving">{{ saving ? '提交中…' : '提交问题' }}</button>
        <button type="button" class="link-btn" @click="showCreate = false">取消</button>
      </div>
    </form>

    <!-- 分派 -->
    <form v-if="showAssign" class="form-card" @submit.prevent="doAssign">
      <h2>分派给专家</h2>
      <label>
        <span>受理专家</span>
        <select v-model="assignExpertId">
          <option v-if="!experts.length" value="">暂无认证专家，请先在专家申请中审核通过</option>
          <option v-for="expert in experts" :key="expert.id" :value="expert.id">{{ expert.displayName }}（{{ expert.direction }}）</option>
        </select>
      </label>
      <div class="row-links">
        <button type="submit" :disabled="!assignExpertId">确认分派</button>
        <button type="button" class="link-btn" @click="showAssign = false">取消</button>
      </div>
    </form>

    <!-- 答复：使用页内对话框，不再调用浏览器 prompt -->
    <div v-if="replyTarget" class="modal-mask" @click.self="replyTarget = null">
      <form class="modal-card" @submit.prevent="submitReply">
        <h2>答复：{{ replyTarget.title }}</h2>
        <label>
          <span>答复内容</span>
          <textarea v-model="replyText" rows="7" maxlength="5000" placeholder="给出判断依据、建议补充的材料或鉴定结论" autofocus />
        </label>
        <div class="row-links">
          <button type="submit" :disabled="replying || !replyText.trim()">{{ replying ? '提交中…' : '提交答复' }}</button>
          <button type="button" class="link-btn" @click="replyTarget = null">取消</button>
        </div>
      </form>
    </div>
  </div>
</template>
