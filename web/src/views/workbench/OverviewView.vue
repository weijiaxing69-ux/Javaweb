<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { getOverview, getOptions, downloadExport } from '../../api/admin/index.js'
import WorkAreaMap from '../../components/common/WorkAreaMap.vue'

const data = ref(null)
const options = ref({ organizations: [] })
const loading = ref(true)
const exporting = ref('')
const error = ref('')
const notice = ref('')

const TASK_LABELS = {
  DRAFT: '草稿', PENDING_ACCEPT: '待接收', PENDING_START: '待开始', RUNNING: '进行中',
  PENDING_REVIEW: '待验收', NEEDS_CORRECTION: '需补正', COMPLETED: '已完成',
  CANCELLED: '已取消', ARCHIVED: '已归档'
}

const filters = reactive({ category: '', organizationId: '', workAreaId: '', from: '', to: '' })

const counts = computed(() => data.value?.counts ?? {})
const taskStates = computed(() => (data.value?.taskStates ?? []).map(row => ({
  label: TASK_LABELS[row.status] ?? row.status,
  status: row.status,
  total: Number(row.total ?? 0)
})))
const maxTask = computed(() => Math.max(1, ...taskStates.value.map(row => row.total)))
const taskTotal = computed(() => taskStates.value.reduce((sum, row) => sum + row.total, 0))
const workAreas = computed(() => data.value?.workAreas ?? [])

const animalTotal = computed(() => Number(counts.value.animalTotal ?? 0))
const plantTotal = computed(() => Number(counts.value.plantTotal ?? 0))
const speciesTotal = computed(() => Math.max(1, Number(counts.value.speciesTotal ?? 0)))
const animalRatio = computed(() => animalTotal.value / speciesTotal.value)

const donut = computed(() => {
  const radius = 52
  const circumference = 2 * Math.PI * radius
  const animal = animalRatio.value * circumference
  return { radius, animal, plant: circumference - animal }
})

// 有中心坐标的作业区才上图；地图组件内部做 WGS84 → GCJ02 转换。
const mappedAreas = computed(() => workAreas.value.filter(area => area.longitude != null && area.latitude != null))

const activeFilters = computed(() => {
  const list = []
  if (filters.category) list.push({ key: 'category', label: filters.category === 'ANIMAL' ? '动物' : '植物' })
  if (filters.organizationId) {
    const org = options.value.organizations.find(item => String(item.id) === String(filters.organizationId))
    list.push({ key: 'organizationId', label: org?.name ?? `单位 ${filters.organizationId}` })
  }
  if (filters.workAreaId) {
    const area = workAreas.value.find(item => String(item.id) === String(filters.workAreaId))
    list.push({ key: 'workAreaId', label: area?.name ?? `作业区 ${filters.workAreaId}` })
  }
  if (filters.from) list.push({ key: 'from', label: `起始 ${filters.from}` })
  if (filters.to) list.push({ key: 'to', label: `截止 ${filters.to}` })
  return list
})

const cards = computed(() => [
  { key: 'species', label: '物种档案', value: counts.value.speciesTotal ?? 0, hint: `动物 ${counts.value.animalTotal ?? 0} · 植物 ${counts.value.plantTotal ?? 0}`, to: '/knowledge/species' },
  { key: 'samples', label: '物种样本', value: counts.value.sampleTotal ?? 0, hint: '图像与音频样本', to: '/recognition/samples' },
  { key: 'observations', label: '观察记录', value: counts.value.observationTotal ?? 0, hint: '野外与个人观察', to: '/recognition/observations' },
  { key: 'tasks', label: '调查任务', value: counts.value.taskTotal ?? 0, hint: `进行中及待办 ${counts.value.activeTaskTotal ?? 0}`, to: '/workbench/tasks' },
  { key: 'areas', label: '作业区', value: counts.value.workAreaTotal ?? 0, hint: '含分区与边界', to: '/fieldwork/work-areas' },
  { key: 'users', label: '平台账号', value: counts.value.userTotal ?? 0, hint: '禁用账号不计入', to: '/workbench/accounts' },
  { key: 'posts', label: '社区内容', value: counts.value.postTotal ?? 0, hint: `科普文章 ${counts.value.articleTotal ?? 0}`, to: '/community/posts' },
  { key: 'questions', label: '专家问题', value: counts.value.questionTotal ?? 0, hint: '含待分配与已关闭', to: '/expert-questions' }
])

async function load() {
  loading.value = true
  error.value = ''
  try {
    data.value = await getOverview(filters)
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

function applyFilters() { load() }

function clearFilters() {
  Object.assign(filters, { category: '', organizationId: '', workAreaId: '', from: '', to: '' })
  load()
}

/** 点击地图中的作业区：写入筛选条件并联动图表、列表。 */
function pickArea(area) {
  filters.workAreaId = filters.workAreaId === String(area.id) ? '' : String(area.id)
  load()
}

async function exportCsv(type) {
  if (exporting.value) return
  exporting.value = type
  error.value = ''
  notice.value = ''
  try {
    const fileName = await downloadExport(type, filters)
    notice.value = `已导出 ${fileName}`
  } catch (exception) {
    error.value = exception.message
  } finally {
    exporting.value = ''
  }
}

onMounted(async () => {
  try {
    options.value = await getOptions()
  } catch {
    // 单位选项失败不阻断概览
  }
  await load()
})
</script>

<template>
  <div class="wb-page">
    <header class="wb-page-head">
      <div>
        <p class="eyebrow">SYSTEM OVERVIEW</p>
        <h1>系统数据概览</h1>
        <p class="wb-page-desc">统计由后端从数据库聚合，筛选条件同时作用于卡片、图表、地图和明细；逻辑删除的数据不计入。</p>
      </div>
      <span v-if="data" class="wb-stamp">统计时间 {{ data.generatedAt?.slice(0, 19).replace('T', ' ') }}</span>
    </header>

    <form class="filter-bar overview-filters" @submit.prevent="applyFilters">
      <select v-model="filters.category" aria-label="类别">
        <option value="">全部类别</option>
        <option value="ANIMAL">动物</option>
        <option value="PLANT">植物</option>
      </select>
      <select v-model="filters.organizationId" aria-label="单位">
        <option value="">全部单位</option>
        <option v-for="org in options.organizations" :key="org.id" :value="org.id">{{ org.name }}</option>
      </select>
      <select v-model="filters.workAreaId" aria-label="作业区">
        <option value="">全部作业区</option>
        <option v-for="area in workAreas" :key="area.id" :value="area.id">{{ area.name }}</option>
      </select>
      <label class="date-field">起<input v-model="filters.from" type="date" aria-label="起始日期" /></label>
      <label class="date-field">止<input v-model="filters.to" type="date" aria-label="截止日期" /></label>
      <button type="submit">筛选</button>
      <button v-if="activeFilters.length" type="button" class="link-btn" @click="clearFilters">清除筛选</button>
      <span class="filter-total">
        <span v-for="chip in activeFilters" :key="chip.key" class="filter-chip">{{ chip.label }}</span>
        <span v-if="!activeFilters.length">全部数据</span>
      </span>
    </form>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" class="wb-loading">正在统计…</p>

    <template v-if="data && !loading">
      <section class="stat-grid" aria-label="关键指标">
        <RouterLink v-for="card in cards" :key="card.key" class="stat-card" :to="card.to">
          <span class="stat-label">{{ card.label }}</span>
          <strong class="stat-value">{{ card.value }}</strong>
          <span class="stat-hint">{{ card.hint }}</span>
        </RouterLink>
      </section>

      <section class="chart-grid">
        <article class="panel">
          <header class="panel-head"><h2>任务状态分布</h2><span>共 {{ taskTotal }} 项</span></header>
          <ul class="bar-chart">
            <li v-for="row in taskStates" :key="row.status">
              <span class="bar-label">{{ row.label }}</span>
              <span class="bar-track"><i :style="{ width: (row.total / maxTask) * 100 + '%' }" :data-status="row.status" /></span>
              <span class="bar-value">{{ row.total }}</span>
            </li>
          </ul>
        </article>

        <article class="panel">
          <header class="panel-head"><h2>物种构成</h2><span>共 {{ counts.speciesTotal ?? 0 }} 种</span></header>
          <div class="donut-wrap">
            <svg viewBox="0 0 140 140" role="img" aria-label="动物与植物物种占比">
              <circle cx="70" cy="70" :r="donut.radius" fill="none" stroke="#dfeae1" stroke-width="18" />
              <circle cx="70" cy="70" :r="donut.radius" fill="none" stroke="#2f6b4e" stroke-width="18"
                      :stroke-dasharray="`${donut.animal} ${donut.plant}`" stroke-linecap="round" transform="rotate(-90 70 70)" />
            </svg>
            <dl class="donut-legend">
              <div><dt><i class="dot animal" />动物</dt><dd>{{ counts.animalTotal ?? 0 }}</dd></div>
              <div><dt><i class="dot plant" />植物</dt><dd>{{ counts.plantTotal ?? 0 }}</dd></div>
              <div><dt>分类节点</dt><dd>{{ counts.taxonTotal ?? 0 }}</dd></div>
            </dl>
          </div>
        </article>
      </section>

      <section class="panel">
        <header class="panel-head">
          <h2>作业区分布</h2>
          <span>高德底图 · 共 {{ workAreas.length }} 个作业区 · 点击标记可按区域筛选</span>
        </header>
        <p v-if="!mappedAreas.length" class="panel-empty">尚未录入带中心坐标的作业区。</p>
        <WorkAreaMap
          v-else
          :areas="mappedAreas"
          :subareas="data.subareas ?? []"
          :selected-id="filters.workAreaId"
          height="380px"
          @select="pickArea"
        />
        <p class="panel-note">标记使用作业区中心经纬度（WGS84 转换为高德坐标系）；上一行统计与下方明细已应用当前筛选条件。</p>
      </section>

      <section class="chart-grid">
        <article class="panel">
          <header class="panel-head">
            <h2>最新物种</h2>
            <RouterLink to="/knowledge/species">全部 →</RouterLink>
          </header>
          <table class="wb-table">
            <thead><tr><th>中文名</th><th>学名</th><th>类别</th></tr></thead>
            <tbody>
              <tr v-for="row in data.recentSpecies" :key="row.id">
                <td><RouterLink :to="`/knowledge/species/${row.id}`">{{ row.nameZh }}</RouterLink></td>
                <td class="muted">{{ row.scientificName }}</td>
                <td>{{ row.category === 'ANIMAL' ? '动物' : '植物' }}</td>
              </tr>
              <tr v-if="!data.recentSpecies?.length"><td colspan="3" class="panel-empty">暂无数据</td></tr>
            </tbody>
          </table>
        </article>

        <article class="panel">
          <header class="panel-head">
            <h2>最新任务</h2>
            <RouterLink to="/workbench/tasks">全部 →</RouterLink>
          </header>
          <table class="wb-table">
            <thead><tr><th>编号</th><th>名称</th><th>状态</th></tr></thead>
            <tbody>
              <tr v-for="row in data.recentTasks" :key="row.id">
                <td class="mono">{{ row.taskNo }}</td>
                <td>{{ row.name }}</td>
                <td><span class="tag">{{ TASK_LABELS[row.status] ?? row.status }}</span></td>
              </tr>
              <tr v-if="!data.recentTasks?.length"><td colspan="3" class="panel-empty">暂无数据</td></tr>
            </tbody>
          </table>
        </article>
      </section>

      <section class="panel">
        <header class="panel-head"><h2>统计导出</h2><span>CSV · 坐标注明 WGS84 与位置来源</span></header>
        <div class="export-actions">
          <button type="button" class="link-btn" :disabled="exporting === 'tasks'" @click="exportCsv('tasks')">
            {{ exporting === 'tasks' ? '导出中…' : '导出任务清单' }}
          </button>
          <button type="button" class="link-btn" :disabled="exporting === 'samples'" @click="exportCsv('samples')">
            {{ exporting === 'samples' ? '导出中…' : '导出样本清单' }}
          </button>
          <button type="button" class="link-btn" :disabled="exporting === 'observations'" @click="exportCsv('observations')">
            {{ exporting === 'observations' ? '导出中…' : '导出观察记录' }}
          </button>
        </div>
        <p class="panel-note">导出使用当前筛选条件；任务与样本不含精确坐标，观察记录附带经纬度与定位来源。</p>
      </section>
    </template>
  </div>
</template>
