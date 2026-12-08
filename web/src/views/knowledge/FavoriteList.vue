<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { knowledge, write } from '../../api/knowledge/index.js'
import { categoryLabels, reviewLabels } from './utils.js'

// 我的收藏：只显示当前用户已收藏且已审核的物种，支持分页和取消收藏。
const rows = ref([])
const total = ref(0)
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')
const filters = reactive({ page: 1, pageSize: 20 })
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / filters.pageSize)))

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await knowledge(`/favorites?page=${filters.page}&pageSize=${filters.pageSize}`)
    rows.value = result.items
    total.value = result.total
    filters.page = result.page
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// 取消收藏用 DELETE /favorites/{speciesId}；成功后重新加载，保持分页数据一致。
async function remove(row) {
  if (!confirm(`取消收藏“${row.nameZh}”？`)) return
  saving.value = true
  error.value = ''
  try {
    await write(`/favorites/${row.speciesId}`, 'DELETE')
    notice.value = '已取消收藏'
    await load()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

function page(delta) {
  filters.page += delta
  load()
}

onMounted(load)
</script>

<template>
  <div class="kn-panel">
    <div class="panel-heading">
      <div>
        <h2>我的收藏</h2>
        <p class="hint">收藏的物种会集中显示在这里，便于快速回访。</p>
      </div>
      <RouterLink class="button secondary" to="/knowledge/species">继续浏览物种</RouterLink>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" role="status">正在读取收藏…</p>

    <template v-else>
      <p v-if="!rows.length" class="empty">还没有收藏任何物种。</p>
      <div v-else class="table-wrap">
        <table>
          <thead><tr><th>图片</th><th>中文名</th><th>学名</th><th>类别</th><th>审核状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <img v-if="row.imageUrl" class="favorite-thumb" :src="row.imageUrl" :alt="`${row.nameZh}（${row.scientificName}）`" />
                <span v-else class="muted">—</span>
              </td>
              <td><RouterLink :to="`/knowledge/species/${row.speciesId}`">{{ row.nameZh }}</RouterLink></td>
              <td><em>{{ row.scientificName }}</em></td>
              <td>{{ categoryLabels[row.category] || row.category }}</td>
              <td><span class="badge" :class="'status-' + String(row.reviewStatus).toLowerCase()">{{ reviewLabels[row.reviewStatus] || row.reviewStatus }}</span></td>
              <td><button class="link-danger" :disabled="saving" @click="remove(row)">取消收藏</button></td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="pagination">
        <span>共 {{ total }} 条 · 第 {{ filters.page }} / {{ totalPages }} 页</span>
        <button class="secondary" :disabled="filters.page <= 1" @click="page(-1)">上一页</button>
        <button class="secondary" :disabled="filters.page >= totalPages" @click="page(1)">下一页</button>
      </div>
    </template>
  </div>
</template>
