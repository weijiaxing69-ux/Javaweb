<script setup>
import { onMounted, ref } from 'vue'
import { knowledge } from '../../api/knowledge/index.js'

const species = ref([])
const articles = ref([])
const speciesTotal = ref(0)
const articleTotal = ref(0)
const loading = ref(true)
const error = ref('')

const STATUS = { APPROVED: '已通过', PENDING: '待审核', RETURNED: '退回修改', PUBLISHED: '已发布', DRAFT: '草稿' }

onMounted(async () => {
  try {
    const [speciesPage, articlePage] = await Promise.all([
      knowledge('/species?pageSize=8'),
      knowledge('/articles?pageSize=8')
    ])
    species.value = speciesPage?.items ?? []
    speciesTotal.value = speciesPage?.total ?? 0
    articles.value = articlePage?.items ?? []
    articleTotal.value = articlePage?.total ?? 0
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="wb-page">
    <header class="wb-page-head">
      <div>
        <p class="eyebrow">SPECIES &amp; KNOWLEDGE</p>
        <h1>物种与知识</h1>
        <p class="wb-page-desc">维护分类树、物种档案与科普内容；编辑与审核在知识模块内完成。</p>
      </div>
      <div class="head-actions">
        <RouterLink class="wb-btn ghost" to="/knowledge/taxa">分类树</RouterLink>
        <RouterLink class="wb-btn" to="/knowledge/species">进入图鉴管理 →</RouterLink>
      </div>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" class="wb-loading">正在读取数据…</p>

    <template v-else>
      <section class="stat-grid compact">
        <RouterLink class="stat-card" to="/knowledge/species">
          <span class="stat-label">物种档案</span><strong class="stat-value">{{ speciesTotal }}</strong><span class="stat-hint">已审核公开</span>
        </RouterLink>
        <RouterLink class="stat-card" to="/knowledge/articles">
          <span class="stat-label">科普文章</span><strong class="stat-value">{{ articleTotal }}</strong><span class="stat-hint">含草稿与已发布</span>
        </RouterLink>
      </section>

      <section class="chart-grid">
        <article class="panel">
          <header class="panel-head"><h2>最新物种</h2><RouterLink to="/knowledge/species">全部 →</RouterLink></header>
          <table class="wb-table">
            <thead><tr><th>中文名</th><th>学名</th><th>状态</th></tr></thead>
            <tbody>
              <tr v-for="row in species" :key="row.id">
                <td><RouterLink :to="`/knowledge/species/${row.id}`">{{ row.nameZh }}</RouterLink></td>
                <td class="muted">{{ row.scientificName }}</td>
                <td><span class="tag">{{ STATUS[row.reviewStatus] ?? row.reviewStatus }}</span></td>
              </tr>
              <tr v-if="!species.length"><td colspan="3" class="panel-empty">暂无物种</td></tr>
            </tbody>
          </table>
        </article>

        <article class="panel">
          <header class="panel-head"><h2>科普文章</h2><RouterLink to="/knowledge/articles">全部 →</RouterLink></header>
          <table class="wb-table">
            <thead><tr><th>标题</th><th>状态</th></tr></thead>
            <tbody>
              <tr v-for="row in articles" :key="row.id">
                <td><RouterLink :to="`/knowledge/articles/${row.id}`">{{ row.title }}</RouterLink></td>
                <td><span class="tag">{{ STATUS[row.status] ?? row.status }}</span></td>
              </tr>
              <tr v-if="!articles.length"><td colspan="2" class="panel-empty">暂无文章</td></tr>
            </tbody>
          </table>
        </article>
      </section>
    </template>
  </div>
</template>
