<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { batchDeleteSamples, deleteSample, listSamples } from '../../api/recognition/samples.js'
import { knowledge } from '../../api/knowledge/index.js'

const MEDIA = { IMAGE: '图片', AUDIO: '音频' }
const REVIEW = { PENDING: '待审核', APPROVED: '已通过', RETURNED: '已退回' }
const REVIEW_TAG = { PENDING: 'tag tag-warn', APPROVED: 'tag', RETURNED: 'tag tag-off' }
const VISIBILITY = { PRIVATE: '仅自己', ORG: '同单位', PUBLIC: '公开' }

const rows = ref([])
const total = ref(0)
const selectedIds = ref([])
const loading = ref(false)
const error = ref('')
const speciesOptions = ref([])
// 演示数据里的文件可能不存在，加载失败的缩略图退化为占位块，避免一排破图。
const brokenMedia = ref(new Set())

function markBroken(id) {
  brokenMedia.value.add(id)
}
const filters = reactive({
  speciesId: '',
  mediaType: '',
  reviewStatus: '',
  unidentifiedOnly: false,
  page: 1,
  pageSize: 20
})

const allSelected = computed(() => rows.value.length > 0 && rows.value.every(item => selectedIds.value.includes(item.sampleId)))
const pages = computed(() => Math.max(1, Math.ceil(total.value / filters.pageSize)))

/** 后端返回 ISO 时间，列表里统一显示到分钟。 */
function when(value) {
  return value ? value.slice(0, 16).replace('T', ' ') : '—'
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await listSamples(filters)
    rows.value = data.items
    total.value = data.total
    filters.page = data.page
    filters.pageSize = data.pageSize
    selectedIds.value = []
  } catch (cause) {
    error.value = cause.message
  } finally {
    loading.value = false
  }
}

/** 物种下拉用中文名，避免让人去记物种编号。 */
async function loadSpeciesOptions() {
  try {
    speciesOptions.value = await knowledge('/species/options')
  } catch {
    speciesOptions.value = []
  }
}

function search() {
  filters.page = 1
  load()
}

function toggleAll() {
  selectedIds.value = allSelected.value ? [] : rows.value.map(item => item.sampleId)
}

function toggle(id) {
  selectedIds.value = selectedIds.value.includes(id)
    ? selectedIds.value.filter(item => item !== id)
    : [...selectedIds.value, id]
}

async function removeBatch() {
  if (!selectedIds.value.length || !window.confirm(`确认删除已选的 ${selectedIds.value.length} 个样本？`)) return
  try {
    const result = await batchDeleteSamples(selectedIds.value)
    if (result.failures.length) {
      window.alert(`成功 ${result.successCount} 个，失败 ${result.failures.length} 个：${result.failures.map(x => x.message).join('；')}`)
    }
    await load()
  } catch (cause) {
    error.value = cause.message
  }
}

async function removeOne(row) {
  if (!window.confirm(`确认删除样本 #${row.sampleId}？`)) return
  try {
    await deleteSample(row.sampleId)
    await load()
  } catch (cause) {
    error.value = cause.message
  }
}

function changePage(offset) {
  const next = filters.page + offset
  if (next < 1 || next > pages.value) return
  filters.page = next
  load()
}

onMounted(() => {
  load()
  loadSpeciesOptions()
})
</script>

<template>
  <div class="wb-page">
    <BackLink to="/zhitu" label="返回知图" />

    <header class="wb-page-head">
      <div>
        <p class="eyebrow">SAMPLE LIBRARY</p>
        <h1>样本管理</h1>
        <p class="wb-page-desc">样本是一份图片或音频素材，可以关联到观察记录。列表只显示你有权查看的样本。</p>
      </div>
      <RouterLink class="wb-btn" to="/recognition/samples/new">上传并新建样本</RouterLink>
    </header>

    <form class="filter-bar" @submit.prevent="search">
      <select v-model="filters.mediaType" aria-label="媒体类型">
        <option value="">全部媒体</option>
        <option value="IMAGE">图片</option>
        <option value="AUDIO">音频</option>
      </select>
      <select v-model="filters.reviewStatus" aria-label="审核状态">
        <option value="">全部审核状态</option>
        <option value="PENDING">待审核</option>
        <option value="APPROVED">已通过</option>
        <option value="RETURNED">已退回</option>
      </select>
      <select v-model="filters.speciesId" aria-label="物种">
        <option value="">全部物种</option>
        <option v-for="species in speciesOptions" :key="species.id" :value="species.id">{{ species.nameZh }}</option>
      </select>
      <label class="check-inline"><input v-model="filters.unidentifiedOnly" type="checkbox"> 只看待鉴定</label>
      <button :disabled="loading" type="submit">{{ loading ? '查询中…' : '查询' }}</button>
      <span class="filter-total">共 {{ total }} 个样本</span>
    </form>

    <p v-if="error" class="error" role="alert">{{ error }}</p>

    <section class="panel">
      <div class="panel-head">
        <h2>样本列表</h2>
        <div class="row-actions">
          <span class="muted">已选 {{ selectedIds.length }} 个</span>
          <button class="link-btn danger" :disabled="!selectedIds.length" @click="removeBatch">批量删除</button>
        </div>
      </div>

      <p v-if="loading" class="wb-loading">正在读取样本…</p>
      <table v-else class="wb-table">
        <thead>
          <tr>
            <th><input :checked="allSelected" type="checkbox" aria-label="全选本页" @change="toggleAll"></th>
            <th>预览</th>
            <th>样本</th>
            <th>物种</th>
            <th>媒体</th>
            <th>审核</th>
            <th>可见范围</th>
            <th>采集时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in rows" :key="row.sampleId">
            <td><input :checked="selectedIds.includes(row.sampleId)" type="checkbox" :aria-label="`选择样本 ${row.sampleId}`" @change="toggle(row.sampleId)"></td>
            <td>
              <img v-if="row.mediaType === 'IMAGE' && !brokenMedia.has(row.sampleId)" class="thumb-sm" :src="row.contentUrl" :alt="`样本 ${row.sampleId} 预览`" @error="markBroken(row.sampleId)">
              <span v-else class="thumb-sm thumb-audio" aria-hidden="true">{{ row.mediaType === 'AUDIO' ? '♪' : '图' }}</span>
            </td>
            <td><RouterLink :to="`/recognition/samples/${row.sampleId}`">#{{ row.sampleId }}</RouterLink></td>
            <td>
              <span v-if="row.speciesName">{{ row.speciesName }}</span>
              <span v-else class="muted">待鉴定</span>
            </td>
            <td><span class="tag">{{ MEDIA[row.mediaType] ?? row.mediaType }}</span></td>
            <td><span :class="REVIEW_TAG[row.reviewStatus] ?? 'tag'">{{ REVIEW[row.reviewStatus] ?? row.reviewStatus }}</span></td>
            <td>{{ VISIBILITY[row.visibility] ?? row.visibility }}</td>
            <td class="muted">{{ when(row.collectedAt) }}</td>
            <td class="row-links">
              <RouterLink :to="`/recognition/samples/${row.sampleId}`">查看</RouterLink>
              <RouterLink v-if="['PENDING', 'RETURNED'].includes(row.reviewStatus)" :to="`/recognition/samples/${row.sampleId}/edit`">编辑</RouterLink>
              <button class="link-btn danger" @click="removeOne(row)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="9" class="panel-empty">没有符合条件的样本</td></tr>
        </tbody>
      </table>

      <div class="pager">
        <span>第 {{ filters.page }} / {{ pages }} 页</span>
        <button type="button" :disabled="filters.page <= 1 || loading" @click="changePage(-1)">上一页</button>
        <button type="button" :disabled="filters.page >= pages || loading" @click="changePage(1)">下一页</button>
      </div>
    </section>
  </div>
</template>
