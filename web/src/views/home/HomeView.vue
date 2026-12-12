<script setup>
import { computed, onMounted, ref } from 'vue'
import { authState } from '../../state/auth.js'
import { workbenchEntry } from '../../config/navigation.js'
import { listPosts } from '../../api/community/index.js'
import { knowledge } from '../../api/knowledge/index.js'

const user = computed(() => authState.user)
const workbench = computed(() => workbenchEntry(user.value))

const posts = ref([])
const questions = ref([])
const featured = ref([])
const loading = ref(true)

const features = [
  {
    key: 'zhitu',
    eyebrow: '识图',
    title: '知图',
    desc: '上传动物、植物或无人机影像，获得候选物种与置信度，并保存为可追溯的识别记录。',
    to: '/zhitu',
    action: '开始识图'
  },
  {
    key: 'zhiyin',
    eyebrow: '知音',
    title: '知音',
    desc: '上传鸟声录音，在本机模型上完成辨识，结果标注来源与置信度，可直接关联观察记录。',
    to: '/zhiyin',
    action: '上传录音'
  },
  {
    key: 'knowledge',
    eyebrow: '图鉴',
    title: '知识',
    desc: '按界门纲目科属种浏览分类树，查看物种档案、科普文章与知识关系。',
    to: '/knowledge',
    action: '浏览图鉴'
  },
  {
    key: 'zhidao',
    eyebrow: '问答',
    title: '知道',
    desc: '用自然语言提问，获得带真实知识来源的模板回答，也可以继续转交专家。',
    to: '/zhidao',
    action: '去提问'
  }
]

function loginLink(target) {
  return { path: '/login', query: { redirect: target } }
}

function statusLabel(status) {
  return {
    PENDING: '待审核', PUBLISHED: '已发布', DRAFT: '草稿',
    RETURNED: '退回修改', REMOVED: '已下架',
    UNASSIGNED: '待分配', PENDING_ACCEPT: '待接收', PROCESSING: '处理中',
    WAITING_SUPPLEMENT: '待补充', ANSWERED: '已答复', CLOSED: '已关闭'
  }[status] ?? status
}

onMounted(async () => {
  try {
    const [postPage, questionPage, speciesPage] = await Promise.allSettled([
      listPosts({ pageSize: 3, status: 'PUBLISHED' }),
      knowledge('/expert-questions?pageSize=3'),
      knowledge('/species?pageSize=4')
    ])
    if (postPage.status === 'fulfilled') posts.value = postPage.value?.items ?? []
    if (questionPage.status === 'fulfilled') questions.value = questionPage.value?.items ?? []
    if (speciesPage.status === 'fulfilled' && speciesPage.value?.items) featured.value = speciesPage.value.items.slice(0, 4)
  } catch {
    // 首页聚合区允许为空：任一数据源不可用时不阻塞整页。
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="home">
    <section class="home-hero">
      <div class="home-hero-copy">
        <p class="eyebrow">SENZHI · 野生动植物识别与知识服务平台</p>
        <h1>让每一次自然观察<br />都能被记录与复核</h1>
        <p class="home-hero-lead">
          识别影像与鸟声，查阅物种图鉴，与社区和专家协作，把野外调查的每个点位沉淀成可追溯的知识。
        </p>
        <div class="home-hero-actions">
          <template v-if="user">
            <RouterLink v-if="workbench" class="home-btn primary" :to="workbench.to">进入{{ workbench.label }}</RouterLink>
            <RouterLink v-else class="home-btn primary" to="/zhitu">开始一次识别</RouterLink>
            <RouterLink class="home-btn ghost" to="/my-records">我的记录</RouterLink>
          </template>
          <template v-else>
            <RouterLink class="home-btn primary" :to="loginLink('/zhitu')">登录后开始使用</RouterLink>
            <RouterLink class="home-btn ghost" to="/register">注册账号</RouterLink>
          </template>
        </div>
        <p class="home-hero-note">
          {{ user ? '当前身份：' + (user.roleCodes?.length ? user.roleCodes.join(' / ') : '注册用户') : '游客可浏览全部公开图鉴、科普与社区内容。' }}
        </p>
      </div>
      <div class="home-hero-side" aria-hidden="true">
        <span class="home-hero-mark">森</span>
        <ul class="home-hero-facts">
          <li><strong>识图 · 知音</strong><span>影像与声学识别</span></li>
          <li><strong>图鉴 · 知道</strong><span>分类树与知识问答</span></li>
          <li><strong>野外 · 专家</strong><span>任务协作与复核</span></li>
        </ul>
      </div>
    </section>

    <section class="home-features" aria-label="核心功能">
      <RouterLink
        v-for="feature in features"
        :key="feature.key"
        :to="user ? feature.to : loginLink(feature.to)"
        class="home-feature-card"
      >
        <span class="home-feature-eyebrow">{{ feature.eyebrow }}</span>
        <h2>{{ feature.title }}</h2>
        <p>{{ feature.desc }}</p>
        <span class="home-feature-link">{{ feature.action }} →</span>
      </RouterLink>
    </section>

    <section v-if="featured.length" class="home-section">
      <div class="home-section-head">
        <div><p class="eyebrow">SPECIES</p><h2>物种速览</h2></div>
        <RouterLink to="/knowledge/species">查看全部图鉴 →</RouterLink>
      </div>
      <div class="home-species">
        <RouterLink
          v-for="item in featured"
          :key="item.id"
          :to="`/knowledge/species/${item.id}`"
          class="home-species-card"
        >
          <img v-if="item.imageUrl" :src="item.imageUrl" :alt="item.nameZh" loading="lazy" />
          <span v-else class="home-species-placeholder">森</span>
          <strong>{{ item.nameZh }}</strong>
          <em>{{ item.scientificName }}</em>
        </RouterLink>
      </div>
    </section>

    <section class="home-section home-split">
      <div class="home-column">
        <div class="home-section-head">
          <div><p class="eyebrow">COMMUNITY</p><h2>社区动态</h2></div>
          <RouterLink to="/community/posts">进入社区 →</RouterLink>
        </div>
        <p v-if="loading" class="home-muted">正在加载…</p>
        <p v-else-if="!posts.length" class="home-empty">社区还没有公开内容，登录后可以发布第一条观察笔记。</p>
        <ul v-else class="home-feed">
          <li v-for="post in posts" :key="post.id">
            <RouterLink :to="`/community/posts/${post.id}`">{{ post.title }}</RouterLink>
            <span class="home-feed-meta">{{ post.category || '观察笔记' }} · {{ statusLabel(post.status) }}</span>
          </li>
        </ul>
      </div>

      <div class="home-column">
        <div class="home-section-head">
          <div><p class="eyebrow">EXPERT</p><h2>公开问答</h2></div>
          <RouterLink to="/expert-questions">全部问答 →</RouterLink>
        </div>
        <p v-if="loading" class="home-muted">正在加载…</p>
        <p v-else-if="!questions.length" class="home-empty">暂时没有公开问答，登录后可以向专家提问。</p>
        <ul v-else class="home-feed">
          <li v-for="question in questions" :key="question.id">
            <RouterLink :to="`/community/expert-questions/${question.id}`">{{ question.title }}</RouterLink>
            <span class="home-feed-meta">{{ statusLabel(question.status) }}</span>
          </li>
        </ul>
      </div>
    </section>

    <section v-if="!user" class="home-join">
      <div>
        <h2>登录后可以做什么？</h2>
        <p>保存识别记录、提交观察、收藏物种、参与社区讨论、申请专家复核，作业人员还可以接收野外任务。</p>
      </div>
      <div class="home-join-actions">
        <RouterLink class="home-btn primary" :to="loginLink('/')">登录</RouterLink>
        <RouterLink class="home-btn ghost" to="/register">注册</RouterLink>
      </div>
    </section>
  </div>
</template>
