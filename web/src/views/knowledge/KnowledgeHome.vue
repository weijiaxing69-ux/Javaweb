<script setup>
import { inject, onMounted, ref } from 'vue'
import { knowledge } from '../../api/knowledge/index.js'
import { categoryLabels } from './utils.js'

// 知识模块概览页：并行读取四个统计接口，任一失败不影响其他卡片显示。
const session = inject('knowledgeSession')
const canReview = inject('knowledgeCanReview')
const stats = ref({ species: 0, articles: 0, favorites: 0, sessions: 0 })
const recent = ref([])
const loading = ref(true)
const error = ref('')

onMounted(async () => {
  loading.value = true
  // allSettled 与 all 的区别：不会因为一个接口失败就整体中断。
  // 收藏与会话是个人数据，游客不请求，避免无意义的 401。
  const personal = session.value
    ? [knowledge('/favorites?pageSize=1'), knowledge('/chat-sessions?pageSize=1')]
    : [Promise.resolve(null), Promise.resolve(null)]
  const results = await Promise.allSettled([
    knowledge('/species?pageSize=6&reviewStatus=APPROVED'),
    knowledge('/articles?pageSize=1&status=PUBLISHED'),
    ...personal
  ])
  if (results[0].status === 'fulfilled') {
    recent.value = results[0].value.items
    stats.value.species = results[0].value.total
  }
  if (results[1].status === 'fulfilled') stats.value.articles = results[1].value.total
  if (results[2].status === 'fulfilled' && results[2].value) stats.value.favorites = results[2].value.total
  if (results[3].status === 'fulfilled' && results[3].value) stats.value.sessions = results[3].value.total
  // 只有四个都失败时才把首页判定为数据读取失败。
  if (results.every(item => item.status === 'rejected')) error.value = results[0].reason?.message || '数据读取失败'
  loading.value = false
})
</script>

<template>
  <div class="kn-home">
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <section class="hero">
      <div>
        <h2>{{ session?.name ? `你好，${session.name}` : '欢迎使用知识服务' }}</h2>
        <p>从分类树进入物种图鉴，查看物种档案、科普文章与知识关系，也可以在“知道”中提问并获得带引用的模板回答。</p>
      </div>
      <div class="hero-actions">
        <RouterLink class="button" to="/knowledge/species">进入物种图鉴</RouterLink>
        <RouterLink class="button secondary" to="/knowledge/chat">去“知道”提问</RouterLink>
      </div>
    </section>

    <p v-if="loading" role="status">正在统计知识库…</p>
    <div v-else class="metric-grid">
      <RouterLink to="/knowledge/species"><strong>{{ stats.species }}</strong><span>可见物种档案</span></RouterLink>
      <RouterLink to="/knowledge/articles"><strong>{{ stats.articles }}</strong><span>科普文章</span></RouterLink>
      <RouterLink to="/knowledge/favorites"><strong>{{ stats.favorites }}</strong><span>我的收藏</span></RouterLink>
      <RouterLink to="/knowledge/chat"><strong>{{ stats.sessions }}</strong><span>知道会话</span></RouterLink>
    </div>

    <section>
      <div class="section-heading">
        <h2>物种速览</h2>
        <RouterLink to="/knowledge/species">查看全部 →</RouterLink>
      </div>
      <div v-if="recent.length" class="species-grid">
        <RouterLink v-for="item in recent" :key="item.id" class="species-card" :to="`/knowledge/species/${item.id}`">
          <img v-if="item.imageUrl" class="species-photo" :src="item.imageUrl" :alt="`${item.nameZh}（${item.scientificName}）`" />
          <span class="tag">{{ categoryLabels[item.category] || item.category }}</span>
          <strong>{{ item.nameZh }}</strong>
          <em>{{ item.scientificName }}</em>
          <span class="muted">{{ item.habitat }}</span>
        </RouterLink>
      </div>
      <p v-else class="hint">当前账号还看不到已公开的物种档案。</p>
    </section>

    <section class="tips">
      <h2>使用提示</h2>
      <ul>
        <li>浏览：按分类树或关键词检索物种，详情页可以收藏和查看知识关系图。</li>
        <li>科普：注册用户可以撰写科普文章，提交后进入审核流程，发布后公开阅读。</li>
        <li v-if="canReview">维护：专家可新建和审核物种、维护知识节点与知识关系。</li>
        <li v-else>贡献：如需补充物种档案，可联系专家或系统管理员开通维护权限。</li>
      </ul>
    </section>
  </div>
</template>
