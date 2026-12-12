<script setup>
import { computed, onMounted, ref } from 'vue'
import { listPosts, batchDelete } from '../../api/community'
import { authState } from '../../state/auth.js'

const CATEGORY = { NOTE: '观察笔记', SCIENCE: '科普分享', IDENTIFICATION: '求鉴定' }
const STATUS = { DRAFT: '草稿', PENDING: '待审核', PUBLISHED: '已发布', RETURNED: '退回修改', OFFLINE: '已下架' }

const items = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const category = ref('')
const keyword = ref('')
const mineOnly = ref(false)
const loading = ref(false)
const error = ref('')
const notice = ref('')
const selectedIds = ref([])

const user = computed(() => authState.user)
// 列表接口不返回 mine 标记，按作者编号判断是不是自己的帖子。
const selfId = computed(() => String(authState.user?.id ?? ''))
const isMine = post => selfId.value !== '' && String(post.authorId) === selfId.value
const allSelected = computed(() => items.value.length > 0 && selectedIds.value.length === items.value.length)
const pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize.value)))

function toggleSelect(id) {
  const index = selectedIds.value.indexOf(id)
  if (index >= 0) selectedIds.value.splice(index, 1)
  else selectedIds.value.push(id)
}
function toggleAll() {
  selectedIds.value = allSelected.value ? [] : items.value.map(post => post.id)
}

async function load(target = page.value) {
  loading.value = true
  error.value = ''
  selectedIds.value = []          // 切页/筛选后清空选择（统一列表规范）
  try {
    const query = { page: String(target), pageSize: String(pageSize.value) }
    if (category.value) query.category = category.value
    if (keyword.value.trim()) query.keyword = keyword.value.trim()
    if (mineOnly.value) query.mine = 'true'
    const data = await listPosts(query)
    items.value = data.items ?? []
    total.value = data.total ?? 0
    page.value = data.page ?? target
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

function search() { load(1) }

async function doBatchDelete() {
  if (!selectedIds.value.length) return
  if (!confirm(`确定删除选中的 ${selectedIds.value.length} 条帖子？仅草稿或已下架内容可删除。`)) return
  error.value = ''
  try {
    const result = await batchDelete('posts', selectedIds.value)
    const failed = result.failures?.length ?? 0
    notice.value = `成功删除 ${result.successCount} 条${failed ? `，失败 ${failed} 条` : ''}`
    selectedIds.value = []
    await load()
  } catch (exception) {
    error.value = exception.message
  }
}

onMounted(() => load(1))
</script>

<template>
  <div class="page-narrow">
    <header class="page-head">
      <p class="eyebrow">COMMUNITY POSTS</p>
      <h1>社区帖子</h1>
      <p class="page-desc">游客只能看到已发布内容；登录用户可以发布草稿，提交审核通过后公开。</p>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <form class="filter-bar" @submit.prevent="search">
      <select v-model="category" aria-label="分类筛选" @change="search">
        <option value="">全部分类</option>
        <option v-for="(label, code) in CATEGORY" :key="code" :value="code">{{ label }}</option>
      </select>
      <input v-model="keyword" placeholder="搜索标题" aria-label="搜索标题" />
      <label v-if="user" class="filter-check"><input v-model="mineOnly" type="checkbox" @change="search" /> 只看我的</label>
      <button type="submit">查询</button>
      <RouterLink v-if="user" class="wb-btn" to="/community/posts/new">发布帖子</RouterLink>
      <RouterLink v-else class="wb-btn" :to="{ path: '/login', query: { redirect: '/community/posts/new' } }">登录后发布</RouterLink>
      <span class="filter-total">共 {{ total }} 条</span>
    </form>

    <p v-if="loading" class="wb-loading">正在读取…</p>

    <section v-else class="panel">
      <div class="list-toolbar">
        <label class="filter-check"><input type="checkbox" :checked="allSelected" @change="toggleAll" /> 全选本页</label>
        <button
          type="button"
          class="link-btn danger"
          :disabled="!selectedIds.length || !user"
          :title="!user ? '登录后才能删除' : ''"
          @click="doBatchDelete"
        >批量删除（{{ selectedIds.length }}）</button>
      </div>

      <ul class="post-list">
        <li v-for="post in items" :key="post.id" class="post-item">
          <input type="checkbox" :checked="selectedIds.includes(post.id)" aria-label="选择帖子" @change="toggleSelect(post.id)" />
          <div class="post-main">
            <RouterLink class="post-title" :to="`/community/posts/${post.id}`">{{ post.title }}</RouterLink>
            <div class="post-meta">
              <span class="tag">{{ CATEGORY[post.category] ?? post.category }}</span>
              <span class="tag" :class="{ 'tag-off': post.status !== 'PUBLISHED' }">{{ STATUS[post.status] ?? post.status }}</span>
              <span>{{ post.likeCount ?? 0 }} 赞 · {{ post.commentCount ?? 0 }} 评论</span>
            </div>
          </div>
          <div class="post-actions">
            <RouterLink :to="`/community/posts/${post.id}`">查看</RouterLink>
            <RouterLink v-if="isMine(post) && post.status !== 'PENDING'" :to="`/community/posts/${post.id}/edit`">编辑</RouterLink>
          </div>
        </li>
        <li v-if="!items.length" class="panel-empty">暂无符合条件的帖子</li>
      </ul>

      <div class="pager">
        <span>共 {{ total }} 条 · 第 {{ page }} / {{ pages }} 页</span>
        <button type="button" :disabled="page <= 1" @click="load(page - 1)">上一页</button>
        <button type="button" :disabled="page >= pages" @click="load(page + 1)">下一页</button>
      </div>
    </section>

  </div>
</template>
