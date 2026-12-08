<script setup>
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { knowledge } from '../../../services/knowledge/index.js'
import { getApiBaseUrl, setApiBaseUrl, serverLabel } from '../../../config/env.js'

// 移动端知识模块单页：顶部三个 Tab（物种/文章/问答），登录后加载对应数据。
// 不引入额外 UI 组件库，用 view/input/button 实现最小可用界面。
const session = ref(null)
const credentials = ref({ username: '', password: '' })
const server = ref(getApiBaseUrl())
const currentServer = ref(serverLabel())
const activeTab = ref('species')
const loading = ref(false)
const saving = ref(false)
const error = ref('')
const notice = ref('')

// 物种 Tab 的状态：列表、总数、关键词、当前选中详情。
const species = ref([])
const speciesTotal = ref(0)
const keyword = ref('')
const selectedSpecies = ref(null)

// 文章 Tab 的状态。
const articles = ref([])
const selectedArticle = ref(null)

// 问答 Tab 的状态：会话列表、当前会话、消息、输入框。
const chatSessions = ref([])
const activeSession = ref(null)
const messages = ref([])
const handedOff = ref([])
const question = ref('')
const newTitle = ref('')

const tabs = [
  ['species', '物种图鉴'],
  ['articles', '科普文章'],
  ['chat', '知道问答']
]
// 与桌面端一致：专家或管理员可以看到未公开内容/维护入口。
const canReview = computed(() => Boolean(session.value && (session.value.admin || session.value.roles?.includes('EXPERT'))))

// H5 下图片可以直接用相对路径；App 下必须拼上用户配置的后端地址。
function imageSrc(path) {
  if (!path) return ''
  return /^https?:\/\//.test(path) ? path : getApiBaseUrl() + path
}

// 保存后端地址；H5 允许留空走 Vite 代理，App/小程序必须填写完整地址。
function saveServer() {
  error.value = ''
  notice.value = ''
  try {
    server.value = setApiBaseUrl(server.value)
    currentServer.value = serverLabel()
    notice.value = server.value ? '服务地址已保存' : '已恢复同源访问'
  } catch (ex) {
    error.value = ex.message
  }
}

// 每次页面显示时尝试读取登录状态；401 只表示未登录，不作为错误弹出。
async function boot() {
  loading.value = true
  error.value = ''
  try {
    session.value = await knowledge('/session')
    await loadTab()
  } catch (ex) {
    if (ex.status !== 401) error.value = ex.message
    session.value = null
  } finally {
    loading.value = false
  }
}

// 登录成功后 services/http.js 会自动保存 CSRF Token，并重新加载当前 Tab。
async function login() {
  saving.value = true
  error.value = ''
  try {
    session.value = await knowledge('/session', 'POST', credentials.value)
    credentials.value.password = ''
    notice.value = `已登录：${session.value.name}`
    await loadTab()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 退出时即使后端 Session 已失效，也要清空本地页面状态。
async function logout() {
  saving.value = true
  try {
    await knowledge('/session', 'DELETE')
  } catch {
    // 会话可能已失效，忽略错误并继续清理本地状态。
  }
  session.value = null
  selectedSpecies.value = null
  selectedArticle.value = null
  activeSession.value = null
  saving.value = false
}

// 根据当前 Tab 调用不同的列表接口。
async function loadTab() {
  if (!session.value) return
  loading.value = true
  error.value = ''
  try {
    if (activeTab.value === 'species') await loadSpecies()
    else if (activeTab.value === 'articles') await loadArticles()
    else await loadChatSessions()
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

function switchTab(tab) {
  activeTab.value = tab
  selectedSpecies.value = null
  selectedArticle.value = null
  activeSession.value = null
  loadTab()
}

// 移动端一次取 50 条，简化分页；桌面端才有完整分页器。
async function loadSpecies() {
  const params = new URLSearchParams({ pageSize: 50, reviewStatus: 'APPROVED' })
  if (keyword.value.trim()) params.set('keyword', keyword.value.trim())
  const result = await knowledge(`/species?${params}`)
  species.value = result.items
  speciesTotal.value = result.total
}

async function openSpecies(item) {
  loading.value = true
  error.value = ''
  try {
    selectedSpecies.value = await knowledge(`/species/${item.id}`)
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// 收藏是幂等开关，返回的 active 决定按钮下一次显示“收藏”还是“取消收藏”。
async function toggleFavorite() {
  saving.value = true
  try {
    const action = selectedSpecies.value.favorited ? 'DELETE' : 'PUT'
    const result = await knowledge(`/favorites/${selectedSpecies.value.id}`, action)
    selectedSpecies.value = { ...selectedSpecies.value, favorited: result.active }
    notice.value = result.active ? '已收藏' : '已取消收藏'
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

async function loadArticles() {
  const result = await knowledge('/articles?pageSize=50')
  articles.value = result.items
}

async function openArticle(item) {
  loading.value = true
  error.value = ''
  try {
    selectedArticle.value = await knowledge(`/articles/${item.id}`)
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

async function loadChatSessions() {
  const result = await knowledge('/chat-sessions?pageSize=50')
  chatSessions.value = result.items
}

// 新建会话后立即进入会话详情，并刷新列表。
async function createChat() {
  if (!newTitle.value.trim()) return
  saving.value = true
  error.value = ''
  try {
    const created = await knowledge('/chat-sessions', 'POST', { title: newTitle.value.trim() })
    newTitle.value = ''
    await openChat(created)
    await loadChatSessions()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

async function openChat(item) {
  loading.value = true
  error.value = ''
  try {
    const detail = await knowledge(`/chat-sessions/${item.id}`)
    activeSession.value = detail
    messages.value = detail.messages || []
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// 提问接口返回 userMessage + assistantMessage，直接追加到消息数组。
async function ask() {
  const text = question.value.trim()
  if (!text || !activeSession.value) return
  saving.value = true
  error.value = ''
  try {
    const result = await knowledge(`/chat-sessions/${activeSession.value.id}/messages`, 'POST', { content: text })
    messages.value.push(result.userMessage, result.assistantMessage)
    if (result.expertQuestionSuggested) notice.value = '暂无直接匹配条目，可在回答下方转专家求助'
    question.value = ''
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 把一条未命中的助手回答转成专家问题；重复提交后端会返回原工单。
async function handoff(message) {
  if (!activeSession.value || saving.value) return
  saving.value = true
  error.value = ''
  notice.value = ''
  try {
    await knowledge(`/chat-sessions/${activeSession.value.id}/expert-questions`, 'POST', { messageId: message.id })
    handedOff.value = [...handedOff.value, message.id]
    notice.value = '已提交专家问题，可在“维护 → 专家问题”查看进展'
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 从详情返回列表，清空选中状态。
function back() {
  selectedSpecies.value = null
  selectedArticle.value = null
  activeSession.value = null
  notice.value = ''
}

function openManage() {
  uni.navigateTo({ url: '/pages/modules/knowledge/manage' })
}

// onShow 在每次页面显示时执行，保证从设置页返回后能重新读取服务地址和登录态。
onShow(boot)
</script>

<template>
  <view class="page">
    <view class="title">物种图鉴与知识服务</view>

    <view v-if="error" class="error">{{ error }}</view>
    <view v-if="notice" class="notice">{{ notice }}</view>

    <view v-if="!session && !loading" class="panel">
      <view class="heading">服务连接</view>
      <input v-model="server" placeholder="例如 http://192.168.1.10:8080；H5 可留空" />
      <button class="small" :disabled="saving" @tap="saveServer">保存服务地址</button>
      <text class="hint">当前：{{ currentServer }}</text>

      <view class="heading">登录后使用</view>
      <text class="hint">物种图鉴和科普文章可登录后浏览；收藏与知道问答按账号保存。</text>
      <input v-model="credentials.username" placeholder="账号" />
      <input v-model="credentials.password" password placeholder="密码" />
      <button :disabled="saving" @tap="login">{{ saving ? '登录中…' : '登录' }}</button>
      <text class="hint">电脑端 H5 可留空地址自动代理；手机 App 请填写电脑局域网地址。</text>
    </view>

    <template v-else-if="session">
      <view class="account">
        <text>{{ session.name }} · {{ canReview ? '专家' : '注册用户' }}</text>
        <view class="account-actions">
          <button v-if="canReview" class="small" @tap="openManage">维护</button>
          <button class="small" @tap="logout">退出</button>
        </view>
      </view>

      <view class="tabs">
        <view v-for="[key, label] of tabs" :key="key" class="tab" :class="{ active: activeTab === key }" @tap="switchTab(key)">{{ label }}</view>
      </view>

      <view v-if="loading" class="hint">正在加载…</view>

      <template v-else-if="activeTab === 'species'">
        <view v-if="selectedSpecies" class="panel">
          <button class="small" @tap="back">← 返回图鉴</button>
          <view class="name">{{ selectedSpecies.nameZh }}</view>
          <view class="latin">{{ selectedSpecies.scientificName }}</view>
          <image v-if="selectedSpecies.imageUrl" class="cover" :src="imageSrc(selectedSpecies.imageUrl)" mode="aspectFill" />
          <text v-if="selectedSpecies.imageUrl" class="hint">图源：Wikimedia Commons / iNaturalist，作者与许可见项目内 species-images/sources.json</text>
          <view class="chips">
            <text class="chip">{{ selectedSpecies.category === 'ANIMAL' ? '动物' : '植物' }}</text>
            <text class="chip">{{ selectedSpecies.reviewStatus === 'APPROVED' ? '已公开' : '待审核' }}</text>
            <text class="chip">样本图 {{ selectedSpecies.sampleCounts?.imageCount ?? 0 }}</text>
            <text class="chip">音频 {{ selectedSpecies.sampleCounts?.audioCount ?? 0 }}</text>
          </view>
          <button :disabled="saving" @tap="toggleFavorite">{{ selectedSpecies.favorited ? '取消收藏' : '收藏物种' }}</button>
          <view class="field"><text class="label">生境</text><text class="value">{{ selectedSpecies.habitat }}</text></view>
          <view class="field"><text class="label">形态特征</text><text class="value">{{ selectedSpecies.morphology }}</text></view>
          <view class="field"><text class="label">简介</text><text class="value">{{ selectedSpecies.introduction }}</text></view>
          <view class="field"><text class="label">资料来源</text><text class="value">{{ selectedSpecies.source }}</text></view>
        </view>

        <template v-else>
          <view class="search">
            <input v-model="keyword" placeholder="输入中文名或学名" />
            <button class="small" @tap="loadSpecies">搜索</button>
          </view>
          <text class="hint">共 {{ speciesTotal }} 个可见物种</text>
          <text class="hint">图源：Wikimedia Commons / iNaturalist，作者与许可见项目内 species-images/sources.json</text>
          <view v-for="item in species" :key="item.id" class="card" @tap="openSpecies(item)">
            <image v-if="item.imageUrl" class="thumb" :src="imageSrc(item.imageUrl)" mode="aspectFill" />
            <view class="row">
              <view class="name">{{ item.nameZh }}</view>
              <text class="chip">{{ item.category === 'ANIMAL' ? '动物' : '植物' }}</text>
            </view>
            <view class="latin">{{ item.scientificName }}</view>
            <view class="hint">{{ item.habitat }}</view>
          </view>
          <view v-if="!species.length" class="hint">暂无物种档案</view>
        </template>
      </template>

      <template v-else-if="activeTab === 'articles'">
        <view v-if="selectedArticle" class="panel">
          <button class="small" @tap="back">← 返回文章</button>
          <view class="name">{{ selectedArticle.title }}</view>
          <text class="hint">作者 {{ selectedArticle.authorId }}</text>
          <text class="article">{{ selectedArticle.body }}</text>
          <view class="field"><text class="label">资料来源</text><text class="value">{{ selectedArticle.source }}</text></view>
        </view>
        <template v-else>
          <view v-for="item in articles" :key="item.id" class="card" @tap="openArticle(item)">
            <view class="name">{{ item.title }}</view>
            <view class="hint">更新于 {{ String(item.updatedAt || '').slice(0, 10) }}</view>
          </view>
          <view v-if="!articles.length" class="hint">暂无已发布文章</view>
        </template>
      </template>

      <template v-else>
        <view v-if="activeSession" class="panel">
          <button class="small" @tap="back">← 返回会话</button>
          <view class="name">{{ activeSession.title }}</view>
          <view class="messages">
            <view v-for="message in messages" :key="message.id" class="message" :class="message.messageType === 'USER' ? 'user' : 'assistant'">
              <text class="bubble">{{ message.content }}</text>
              <view v-if="message.references?.length" class="references">
                <text class="label">引用：</text>
                <text v-for="(reference, index) in message.references" :key="reference.id || index" class="hint">{{ reference.entityName }}{{ index < message.references.length - 1 ? '、' : '' }}</text>
              </view>
              <button v-if="message.messageType === 'ASSISTANT' && message.answerMode !== 'EXPERT' && !message.references?.length && !handedOff.includes(message.id)"
                      class="small" :disabled="saving" @tap="handoff(message)">转专家求助</button>
            </view>
          </view>
          <input v-model="question" placeholder="输入问题" />
          <button :disabled="saving || !question.trim()" @tap="ask">{{ saving ? '回答中…' : '提问' }}</button>
        </view>
        <template v-else>
          <view class="search">
            <input v-model="newTitle" placeholder="新会话标题" />
            <button class="small" :disabled="saving || !newTitle.trim()" @tap="createChat">新建</button>
          </view>
          <view v-for="item in chatSessions" :key="item.id" class="card" @tap="openChat(item)">
            <view class="name">{{ item.title }}</view>
            <view class="hint">更新于 {{ String(item.updatedAt || '').slice(0, 10) }}</view>
          </view>
          <view v-if="!chatSessions.length" class="hint">还没有会话，新建一个开始提问。</view>
        </template>
      </template>
    </template>
  </view>
</template>

<style scoped>
.page{padding:28rpx}
.title{font-size:40rpx;font-weight:700;margin-bottom:24rpx}
.panel{padding:26rpx;background:white;border:1rpx solid #d4e1d7;border-radius:14rpx;margin:20rpx 0}
.heading{font-size:32rpx;font-weight:600;margin-bottom:12rpx}
.account{display:flex;justify-content:space-between;align-items:center;font-size:28rpx;margin-bottom:18rpx}
.account-actions{display:flex;gap:10rpx}
.tabs{display:flex;gap:12rpx;margin-bottom:20rpx}
.tab{flex:1;text-align:center;padding:16rpx 0;background:white;border-radius:10rpx;font-size:28rpx}
.tab.active{background:#dce9df;font-weight:700}
.search{display:flex;gap:12rpx;margin-bottom:16rpx}
.search input{flex:1;height:80rpx;box-sizing:border-box;padding:16rpx;background:white;border-radius:10rpx;border:1rpx solid #c6d6ca}
.card{padding:22rpx;background:white;border:1rpx solid #d4e1d7;border-radius:12rpx;margin:14rpx 0}
.thumb{display:block;width:100%;height:260rpx;border-radius:10rpx;margin-bottom:14rpx;background:#eaf1ec}
.cover{display:block;width:100%;height:420rpx;border-radius:12rpx;margin:16rpx 0;background:#eaf1ec}
.row{display:flex;justify-content:space-between;align-items:center;gap:12rpx}
.name{font-size:32rpx;font-weight:600;color:#225d3e;margin:6rpx 0}
.latin{font-size:26rpx;color:#5e7466;font-style:italic}
.chips{display:flex;gap:10rpx;flex-wrap:wrap;margin:14rpx 0}
.chip{font-size:24rpx;background:#eaf1ec;border-radius:6rpx;padding:4rpx 10rpx;color:#2e5b3f}
.field{margin:18rpx 0}
.label{display:block;font-size:26rpx;color:#6d8073}
.value,.article{display:block;font-size:28rpx;line-height:1.8;white-space:pre-wrap}
.article{margin:18rpx 0}
.hint{font-size:25rpx;color:#617867;line-height:1.7}
.error{color:#8b3028;background:#f9e9e4;padding:16rpx;border-radius:8rpx;margin:12rpx 0}
.notice{color:#235e39;background:#e3f1e6;padding:16rpx;border-radius:8rpx;margin:12rpx 0}
.small{margin:10rpx 0;font-size:25rpx;padding:8rpx 18rpx;align-self:flex-start}
.messages{max-height:620rpx;overflow-y:auto;padding:12rpx;background:#f0f5f1;border-radius:10rpx;margin:16rpx 0}
.message{display:flex;flex-direction:column;margin:12rpx 0}
.message.user{align-items:flex-end}
.bubble{display:block;max-width:88%;padding:14rpx 18rpx;background:white;border-radius:10rpx;font-size:27rpx;line-height:1.7}
.message.user .bubble{background:#e4efe7}
.references{margin-top:6rpx;font-size:24rpx}
</style>
