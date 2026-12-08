<script setup>
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { knowledge } from '../../../services/knowledge/index.js'

// 移动端维护入口：专家/管理员审核物种、关系和文章，并维护独立知识节点。
const session = ref(null)
const activeTab = ref('species')
const loading = ref(false)
const saving = ref(false)
const error = ref('')
const notice = ref('')

const pendingSpecies = ref([])
const articles = ref([])
const pendingRelations = ref([])
const entities = ref([])
const expertQuestions = ref([])
const selectedExpertQuestion = ref(null)
const expertReply = ref('')
const relationForm = reactive({ subjectId: '', predicate: '', objectId: '', source: '', reviewStatus: 'APPROVED' })
const entityForm = reactive({ entityType: 'HABITAT', name: '', description: '', source: '' })

const tabs = [
  ['species', '物种待审'],
  ['articles', '文章'],
  ['relations', '关系待审'],
  ['nodes', '知识节点'],
  ['expert', '专家问题']
]
const reviewLabels = { PENDING: '待审核', APPROVED: '已通过', RETURNED: '已退回' }
const articleLabels = { DRAFT: '草稿', PENDING: '待审核', PUBLISHED: '已发布', RETURNED: '已退回', OFFLINE: '已下线' }
const expertStatusLabels = {
  UNASSIGNED: '待分派',
  PENDING_ACCEPT: '待受理',
  PROCESSING: '处理中',
  WAITING_SUPPLEMENT: '待补充',
  ANSWERED: '已答复',
  CLOSED: '已关闭'
}
const expertStatusFilter = ref('UNASSIGNED')
const expertStatusOptions = computed(() => [
  { value: '', label: '全部状态' },
  ...Object.entries(expertStatusLabels).map(([value, label]) => ({ value, label }))
])
const expertStatusLabel = computed(() =>
  expertStatusOptions.value.find(item => item.value === expertStatusFilter.value)?.label || '全部状态'
)
const entityLabels = { SPECIES: '物种', OBSERVATION: '观察', ARTICLE: '文章', HABITAT: '生境', FOOD: '食物', OTHER: '其他' }
const nodeTypes = ['HABITAT', 'FOOD', 'OTHER']
const nodeTypeLabels = nodeTypes.map(value => entityLabels[value])

const canReview = computed(() => Boolean(session.value && (session.value.admin || session.value.roles?.includes('EXPERT'))))
const entityOptions = computed(() => entities.value.map(item => `${item.name}（${entityLabels[item.entityType] || item.entityType}）`))

function entityName(id, placeholder) {
  const item = entities.value.find(entity => String(entity.id) === String(id))
  return item ? item.name : placeholder
}

async function boot() {
  loading.value = true
  error.value = ''
  try {
    session.value = await knowledge('/session')
    if (!canReview.value) {
      error.value = '仅专家或系统管理员可以进入维护页面'
      return
    }
    await loadTab()
  } catch (ex) {
    error.value = ex.message
    session.value = null
  } finally {
    loading.value = false
  }
}

async function loadTab() {
  if (!canReview.value) return
  loading.value = true
  error.value = ''
  try {
    if (activeTab.value === 'species') await loadSpecies()
    else if (activeTab.value === 'articles') await loadArticles()
    else if (activeTab.value === 'relations') await loadRelations()
    else if (activeTab.value === 'expert') await loadExpertQuestions()
    else await loadEntities()
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

function switchTab(tab) {
  activeTab.value = tab
  notice.value = ''
  loadTab()
}

async function loadSpecies() {
  const result = await knowledge('/species?reviewStatus=PENDING&pageSize=50')
  pendingSpecies.value = result.items
}

async function loadArticles() {
  const query = session.value?.admin ? 'status=PENDING&pageSize=50' : 'mine=true&pageSize=50'
  const result = await knowledge(`/articles?${query}`)
  articles.value = result.items
}

async function loadRelations() {
  const [relationResult, entityResult] = await Promise.all([
    knowledge('/relations?reviewStatus=PENDING&pageSize=50'),
    knowledge('/entities?pageSize=100')
  ])
  pendingRelations.value = relationResult.items
  entities.value = entityResult.items
}

async function loadEntities() {
  const result = await knowledge('/entities?pageSize=100')
  entities.value = result.items
}

async function loadExpertQuestions() {
  const query = expertStatusFilter.value ? `?status=${expertStatusFilter.value}&pageSize=50` : '?pageSize=50'
  const result = await knowledge(`/expert-questions${query}`)
  expertQuestions.value = result.items
}

function pickExpertStatus(event) {
  expertStatusFilter.value = expertStatusOptions.value[Number(event.detail.value)].value
  loadExpertQuestions()
}

async function openExpertQuestion(item) {
  error.value = ''
  notice.value = ''
  expertReply.value = ''
  try {
    selectedExpertQuestion.value = await knowledge(`/expert-questions/${item.id}`)
  } catch (ex) {
    error.value = ex.message
  }
}

async function acceptExpertQuestion() {
  if (!selectedExpertQuestion.value) return
  saving.value = true
  error.value = ''
  try {
    selectedExpertQuestion.value = await knowledge(`/expert-questions/${selectedExpertQuestion.value.id}/accept`, 'POST')
    notice.value = '已受理该问题'
    await loadExpertQuestions()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

async function replyExpertQuestion() {
  if (!selectedExpertQuestion.value || !expertReply.value.trim()) return
  saving.value = true
  error.value = ''
  try {
    selectedExpertQuestion.value = await knowledge(`/expert-questions/${selectedExpertQuestion.value.id}/reply`, 'POST', {
      content: expertReply.value.trim()
    })
    expertReply.value = ''
    notice.value = '答复已发送，并已回写到提问人的问答会话'
    await loadExpertQuestions()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

function editSpecies(item) {
  uni.navigateTo({ url: `/pages/modules/knowledge/species-edit${item ? `?id=${item.id}` : ''}` })
}

async function reviewSpecies(item, reviewStatus) {
  saving.value = true
  error.value = ''
  try {
    await knowledge(`/species/${item.id}`, 'PATCH', { reviewStatus })
    notice.value = `已将 ${item.nameZh} 标记为${reviewLabels[reviewStatus]}`
    await loadSpecies()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

function editArticle(item) {
  uni.navigateTo({ url: `/pages/modules/knowledge/article-edit${item ? `?id=${item.id}` : ''}` })
}

async function submitArticle(item) {
  saving.value = true
  error.value = ''
  try {
    await knowledge(`/articles/${item.id}/submit`, 'POST')
    notice.value = '文章已提交审核'
    await loadArticles()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

async function reviewArticle(item, status) {
  saving.value = true
  error.value = ''
  try {
    const detail = await knowledge(`/articles/${item.id}`)
    await knowledge(`/articles/${item.id}`, 'PATCH', {
      title: detail.title,
      body: detail.body,
      source: detail.source,
      status
    })
    notice.value = `文章已标记为${articleLabels[status]}`
    await loadArticles()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

async function reviewRelation(item, reviewStatus) {
  saving.value = true
  error.value = ''
  try {
    await knowledge(`/relations/${item.id}`, 'PATCH', { reviewStatus })
    notice.value = `关系已标记为${reviewLabels[reviewStatus]}`
    await loadRelations()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

function pickSubject(event) {
  relationForm.subjectId = entities.value[Number(event.detail.value)]?.id || ''
}

function pickObject(event) {
  relationForm.objectId = entities.value[Number(event.detail.value)]?.id || ''
}

async function createRelation() {
  saving.value = true
  error.value = ''
  try {
    if (!relationForm.subjectId || !relationForm.objectId) throw new Error('请选择主体和客体节点')
    if (relationForm.subjectId === relationForm.objectId) throw new Error('主体和客体不能相同')
    await knowledge('/relations', 'POST', relationForm)
    notice.value = '知识关系已创建'
    Object.assign(relationForm, { subjectId: '', predicate: '', objectId: '', source: '', reviewStatus: 'APPROVED' })
    await loadRelations()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

async function createEntity() {
  saving.value = true
  error.value = ''
  try {
    if (!entityForm.name.trim()) throw new Error('请填写节点名称')
    if (!entityForm.source.trim()) throw new Error('请填写节点来源')
    await knowledge('/entities', 'POST', { ...entityForm })
    notice.value = '知识节点已创建'
    Object.assign(entityForm, { entityType: 'HABITAT', name: '', description: '', source: '' })
    await loadEntities()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

function pickNodeType(event) {
  entityForm.entityType = nodeTypes[Number(event.detail.value)]
}

function pickReviewStatus(event) {
  relationForm.reviewStatus = ['PENDING', 'APPROVED', 'RETURNED'][Number(event.detail.value)]
}

onShow(boot)
</script>

<template>
  <view class="page">
    <view class="title">知识维护</view>
    <view v-if="error" class="error">{{ error }}</view>
    <view v-if="notice" class="notice">{{ notice }}</view>
    <view v-if="loading" class="hint">正在加载…</view>

    <template v-else-if="canReview">
      <view class="tabs">
        <view v-for="[key, label] of tabs" :key="key" class="tab" :class="{ active: activeTab === key }" @tap="switchTab(key)">{{ label }}</view>
      </view>

      <template v-if="activeTab === 'species'">
        <button class="action" :disabled="saving" @tap="editSpecies()">＋ 新建物种档案</button>
        <view v-for="item in pendingSpecies" :key="item.id" class="card">
          <view class="row">
            <view class="name">{{ item.nameZh }}</view>
            <text class="chip">{{ reviewLabels[item.reviewStatus] || item.reviewStatus }}</text>
          </view>
          <view class="latin">{{ item.scientificName }}</view>
          <view class="hint">{{ item.habitat }}</view>
          <view class="buttons">
            <button class="small" :disabled="saving" @tap="reviewSpecies(item, 'APPROVED')">通过</button>
            <button class="small" :disabled="saving" @tap="reviewSpecies(item, 'RETURNED')">退回</button>
            <button class="small" :disabled="saving" @tap="editSpecies(item)">编辑</button>
          </view>
        </view>
        <view v-if="!pendingSpecies.length" class="hint">暂无待审核物种。</view>
      </template>

      <template v-else-if="activeTab === 'articles'">
        <button class="action" :disabled="saving" @tap="editArticle()">＋ 写科普文章</button>
        <view v-for="item in articles" :key="item.id" class="card">
          <view class="row">
            <view class="name">{{ item.title }}</view>
            <text class="chip">{{ articleLabels[item.status] || item.status }}</text>
          </view>
          <view class="hint">更新于 {{ String(item.updatedAt || '').slice(0, 10) }}</view>
          <view class="buttons">
            <button v-if="session?.admin && item.status === 'PENDING'" class="small" :disabled="saving" @tap="reviewArticle(item, 'PUBLISHED')">发布</button>
            <button v-if="session?.admin && item.status === 'PENDING'" class="small" :disabled="saving" @tap="reviewArticle(item, 'RETURNED')">退回</button>
            <button v-if="!session?.admin && ['DRAFT', 'RETURNED'].includes(item.status)" class="small" :disabled="saving" @tap="submitArticle(item)">提交审核</button>
            <button class="small" :disabled="saving" @tap="editArticle(item)">编辑</button>
          </view>
        </view>
        <view v-if="!articles.length" class="hint">{{ session?.admin ? '暂无待审核文章。' : '你还没有文章，先写一篇吧。' }}</view>
      </template>

      <template v-else-if="activeTab === 'relations'">
        <view v-for="item in pendingRelations" :key="item.id" class="card">
          <view class="name">{{ item.subjectName || '未公开节点' }} → {{ item.predicate }} → {{ item.objectName || '未公开节点' }}</view>
          <view class="hint">{{ item.source }}</view>
          <view class="buttons">
            <button class="small" :disabled="saving" @tap="reviewRelation(item, 'APPROVED')">通过</button>
            <button class="small" :disabled="saving" @tap="reviewRelation(item, 'RETURNED')">退回</button>
          </view>
        </view>
        <view v-if="!pendingRelations.length" class="hint">暂无待审核关系。</view>

        <view class="panel">
          <view class="heading">新建知识关系</view>
          <picker mode="selector" :range="entityOptions" @change="pickSubject">
            <view class="picker">{{ entityName(relationForm.subjectId, '选择主体节点') }}</view>
          </picker>
          <picker mode="selector" :range="entityOptions" @change="pickObject">
            <view class="picker">{{ entityName(relationForm.objectId, '选择客体节点') }}</view>
          </picker>
          <input v-model="relationForm.predicate" placeholder="关系类型，例如：栖息于" />
          <textarea v-model="relationForm.source" placeholder="关系来源" />
          <picker mode="selector" :range="['待审核', '已通过', '已退回']" @change="pickReviewStatus">
            <view class="picker">审核状态：{{ reviewLabels[relationForm.reviewStatus] }}</view>
          </picker>
          <button class="action" :disabled="saving" @tap="createRelation">{{ saving ? '保存中…' : '创建关系' }}</button>
        </view>
      </template>

      <template v-else-if="activeTab === 'expert'">
        <view v-if="selectedExpertQuestion" class="panel">
          <button class="small" @tap="selectedExpertQuestion = null">← 返回专家问题</button>
          <view class="name">{{ selectedExpertQuestion.title }}</view>
          <view class="hint">提问人：{{ selectedExpertQuestion.askerName }} · {{ expertStatusLabels[selectedExpertQuestion.status] || selectedExpertQuestion.status }}</view>
          <view class="pre">{{ selectedExpertQuestion.background }}</view>
          <view v-if="selectedExpertQuestion.messages?.length" class="messages">
            <view v-for="message in selectedExpertQuestion.messages" :key="message.id" class="message">
              <text class="hint">{{ message.authorName }} · {{ String(message.createdAt || '').replace('T', ' ').slice(0, 16) }}</text>
              <text class="bubble">{{ message.content }}</text>
            </view>
          </view>
          <button v-if="['UNASSIGNED', 'PENDING_ACCEPT'].includes(selectedExpertQuestion.status)"
                  class="small" :disabled="saving" @tap="acceptExpertQuestion">受理该问题</button>
          <view v-if="['UNASSIGNED', 'PENDING_ACCEPT'].includes(selectedExpertQuestion.status)" class="hint">专家请先受理；管理员可直接答复。</view>
          <view v-if="!['ANSWERED', 'CLOSED'].includes(selectedExpertQuestion.status)">
            <textarea v-model="expertReply" placeholder="输入专家答复，发送后会追加到提问人的问答会话" />
            <button class="action" :disabled="saving || !expertReply.trim()" @tap="replyExpertQuestion">{{ saving ? '发送中…' : '发送答复' }}</button>
          </view>
          <view v-else class="hint">{{ selectedExpertQuestion.status === 'ANSWERED' ? '该问题已答复。' : '该问题已关闭。' }}</view>
        </view>

        <template v-else>
          <picker :range="expertStatusOptions" range-key="label" @change="pickExpertStatus">
            <view class="action">筛选：{{ expertStatusLabel }}</view>
          </picker>
          <view v-for="item in expertQuestions" :key="item.id" class="card" @tap="openExpertQuestion(item)">
            <view class="row">
              <view class="name">{{ item.title }}</view>
              <text class="chip">{{ expertStatusLabels[item.status] || item.status }}</text>
            </view>
            <view class="hint">提问人：{{ item.askerName }} · {{ String(item.createdAt || '').replace('T', ' ').slice(0, 16) }}</view>
          </view>
          <view v-if="!expertQuestions.length" class="hint">暂无待处理专家问题。</view>
        </template>
      </template>

      <template v-else>
        <view class="panel">
          <view class="heading">新建独立知识节点</view>
          <picker mode="selector" :range="nodeTypeLabels" @change="pickNodeType">
            <view class="picker">类型：{{ entityLabels[entityForm.entityType] }}</view>
          </picker>
          <input v-model="entityForm.name" placeholder="节点名称，例如：山地湿地" />
          <textarea v-model="entityForm.description" placeholder="节点简介（可选）" />
          <textarea v-model="entityForm.source" placeholder="资料来源" />
          <button class="action" :disabled="saving" @tap="createEntity">{{ saving ? '保存中…' : '创建节点' }}</button>
        </view>

        <view class="heading">现有知识节点（前 100 条）</view>
        <view v-for="item in entities" :key="item.id" class="card">
          <view class="row">
            <view class="name">{{ item.name }}</view>
            <text class="chip">{{ entityLabels[item.entityType] || item.entityType }}</text>
          </view>
          <view class="hint">{{ item.source }}</view>
        </view>
      </template>
    </template>
  </view>
</template>

<style scoped>
.page{padding:28rpx}
.title{font-size:40rpx;font-weight:700;margin-bottom:24rpx}
.tabs{display:flex;gap:10rpx;margin-bottom:20rpx;flex-wrap:wrap}
.tab{flex:1;min-width:150rpx;text-align:center;padding:16rpx 0;background:white;border-radius:10rpx;font-size:26rpx}
.tab.active{background:#dce9df;font-weight:700}
.card,.panel{padding:22rpx;background:white;border:1rpx solid #d4e1d7;border-radius:12rpx;margin:14rpx 0}
.row{display:flex;justify-content:space-between;align-items:center;gap:12rpx}
.name{font-size:30rpx;font-weight:600;color:#225d3e;margin:6rpx 0}
.latin{font-size:25rpx;color:#5e7466;font-style:italic}
.chip{font-size:24rpx;background:#eaf1ec;border-radius:6rpx;padding:4rpx 10rpx;color:#2e5b3f}
.hint{font-size:25rpx;color:#617867;line-height:1.7}
.heading{font-size:30rpx;font-weight:600;margin:18rpx 0 12rpx}
.picker{background:#f7faf7;border:1rpx solid #c6d6ca;border-radius:10rpx;padding:18rpx;margin:12rpx 0;font-size:27rpx}
input,textarea{background:#f7faf7;border:1rpx solid #c6d6ca;border-radius:10rpx;padding:18rpx;margin:12rpx 0;font-size:27rpx;width:100%;box-sizing:border-box}
textarea{min-height:130rpx}
.buttons{display:flex;gap:10rpx;margin-top:12rpx;flex-wrap:wrap}
.action{margin:16rpx 0;font-size:27rpx}
.small{font-size:25rpx;padding:8rpx 18rpx;margin:0}
.pre{white-space:pre-wrap;font-size:26rpx;line-height:1.7;color:#334;background:#f7faf7;padding:16rpx;border-radius:8rpx;margin:12rpx 0}
.messages{background:#f0f5f1;border-radius:10rpx;padding:12rpx;margin:12rpx 0}
.message{display:flex;flex-direction:column;margin:10rpx 0}
.bubble{background:white;border-radius:10rpx;padding:12rpx;font-size:26rpx;line-height:1.7;margin-top:6rpx}
.error{color:#8b3028;background:#f9e9e4;padding:16rpx;border-radius:8rpx;margin:12rpx 0}
.notice{color:#235e39;background:#e3f1e6;padding:16rpx;border-radius:8rpx;margin:12rpx 0}
</style>
