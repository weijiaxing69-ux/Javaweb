<script setup>
import { computed, inject, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { knowledge } from '../../api/knowledge/index.js'
import { categoryLabels, flattenTaxa, reviewLabels } from './utils.js'

const route = useRoute()
const router = useRouter()
const session = inject('knowledgeSession')
const canReview = inject('knowledgeCanReview')

const rows = ref([])
const total = ref(0)
const loading = ref(true)
const error = ref('')
const taxonOptions = ref([])
const filters = reactive({
  keyword: '',
  category: '',
  taxonId: String(route.query.taxonId || ''),
  reviewStatus: 'APPROVED',
  page: 1,
  pageSize: 20
})

const canCreate = computed(() => canReview.value)
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / filters.pageSize)))

async function loadTaxa() {
  try {
    const tree = await knowledge('/taxa/tree')
    taxonOptions.value = flattenTaxa(tree).filter(item => item.rankCode === 'SPECIES')
  } catch {
    taxonOptions.value = []
  }
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams()
    for (const [key, value] of Object.entries(filters)) {
      if (value !== '' && value != null) params.set(key, value)
    }
    const result = await knowledge(`/species?${params}`)
    rows.value = result.items
    total.value = result.total
    filters.page = result.page
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

function search() {
  filters.page = 1
  load()
}

function changeTaxon() {
  filters.page = 1
  router.replace({ path: '/knowledge/species', query: filters.taxonId ? { taxonId: filters.taxonId } : {} })
  load()
}

function page(delta) {
  filters.page += delta
  load()
}

function canEdit(row) {
  return canReview.value || (session.value && row.maintainerId === session.value.id)
}

onMounted(() => {
  loadTaxa()
  load()
})

watch(() => route.query.taxonId, value => {
  if (String(value || '') !== filters.taxonId) {
    filters.taxonId = String(value || '')
    filters.page = 1
    load()
  }
})
</script>

<template>
  <div class="kn-panel">
    <div class="panel-heading">
      <div>
        <h2>物种图鉴</h2>
        <p class="hint">按名称、分类和类别检索已通过审核的物种档案；待审内容仅在明确筛选后供维护人员查看。</p>
      </div>
      <RouterLink v-if="canCreate" class="button" to="/knowledge/species/new">新建物种档案</RouterLink>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>

    <form class="toolbar" @submit.prevent="search">
      <input v-model="filters.keyword" aria-label="物种关键词" placeholder="中文名或学名" />
      <select v-model="filters.category" aria-label="物种类别" @change="search">
        <option value="">全部类别</option>
        <option value="ANIMAL">动物</option>
        <option value="PLANT">植物</option>
      </select>
      <select v-model="filters.taxonId" aria-label="分类筛选" @change="changeTaxon">
        <option value="">全部分类</option>
        <option v-for="item in taxonOptions" :key="item.id" :value="item.id">{{ item.nameZh }}（{{ item.scientificName }}）</option>
      </select>
      <select v-if="canReview" v-model="filters.reviewStatus" aria-label="审核状态" @change="search">
        <option value="">全部（含待审）</option>
        <option value="APPROVED">已通过</option>
        <option value="PENDING">待审核</option>
        <option value="RETURNED">已退回</option>
      </select>
      <button>查询</button>
    </form>

    <p v-if="loading" role="status">正在读取物种档案…</p>
    <template v-else>
      <div v-if="!rows.length" class="empty">暂无符合条件的物种档案</div>
      <div v-else class="species-grid">
        <article v-for="row in rows" :key="row.id" class="species-card">
          <img v-if="row.imageUrl" class="species-photo" :src="row.imageUrl" :alt="`${row.nameZh}（${row.scientificName}）`" />
          <div class="card-top">
            <span class="tag">{{ categoryLabels[row.category] || row.category }}</span>
            <span class="badge" :class="'status-' + String(row.reviewStatus).toLowerCase()">{{ reviewLabels[row.reviewStatus] || row.reviewStatus }}</span>
          </div>
          <RouterLink :to="`/knowledge/species/${row.id}`"><strong>{{ row.nameZh }}</strong></RouterLink>
          <em>{{ row.scientificName }}</em>
          <span class="muted">{{ row.habitat }}</span>
          <span v-if="row.protectionLevel" class="protection">保护级别：{{ row.protectionLevel }}</span>
          <span class="card-actions">
            <RouterLink v-if="canEdit(row)" :to="`/knowledge/species/${row.id}/edit`">编辑</RouterLink>
            <RouterLink :to="`/knowledge/species/${row.id}/graph`">知识关系图</RouterLink>
          </span>
        </article>
      </div>

      <div class="pagination">
        <span>共 {{ total }} 条 · 第 {{ filters.page }} / {{ totalPages }} 页</span>
        <button class="secondary" :disabled="filters.page <= 1" @click="page(-1)">上一页</button>
        <button class="secondary" :disabled="filters.page >= totalPages" @click="page(1)">下一页</button>
        <select v-model.number="filters.pageSize" aria-label="每页条数" @change="search">
          <option v-for="n of [10, 20, 50]" :key="n">{{ n }}</option>
        </select>
      </div>
    </template>
  </div>
</template>
