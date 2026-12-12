<script setup>
import { onMounted, ref } from 'vue'
import { listPosts, submitPost, deletePost } from '../../api/community'
import BackLink from '../../components/common/BackLink.vue'

const CATEGORY = { NOTE: '观察笔记', SCIENCE: '科普分享', IDENTIFICATION: '求鉴定' }
const STATUS = { DRAFT: '草稿', PENDING: '待审核', PUBLISHED: '已发布', RETURNED: '退回修改', OFFLINE: '已下架' }

const rows = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 20
const status = ref('')
const loading = ref(true)
const error = ref('')
const notice = ref('')
const busyId = ref(null)

async function load(target = page.value) {
  loading.value = true
  error.value = ''
  try {
    const query = { mine: 'true', page: String(target), pageSize: String(pageSize) }
    if (status.value) query.status = status.value
    const result = await listPosts(query)
    rows.value = result.items ?? []
    total.value = result.total ?? 0
    page.value = result.page ?? target
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

async function submit(row) {
  if (!confirm(`确认提交《${row.title}》进入审核？提交期间不能修改公开版本。`)) return
  busyId.value = row.id
  error.value = ''
  try {
    await submitPost(row.id)
    notice.value = '已提交审核'
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    busyId.value = null
  }
}

async function remove(row) {
  if (!confirm(`确定删除《${row.title}》？删除后不可恢复。`)) return
  busyId.value = row.id
  error.value = ''
  try {
    await deletePost(row.id)
    notice.value = '已删除'
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    busyId.value = null
  }
}

function canEdit(row) {
  return row.status !== 'PENDING'
}

onMounted(() => load(1))
</script>

<template>
  <div class="page-narrow">
    <BackLink to="/community" label="返回社区" />

    <header class="page-head">
      <p class="eyebrow">MY POSTS</p>
      <h1>我的帖子</h1>
      <p class="page-desc">管理本人发布的观察笔记与科普文章：草稿可提交审核，退回后可修改再提交。</p>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <form class="filter-bar" @submit.prevent="load(1)">
      <select v-model="status" aria-label="状态筛选" @change="load(1)">
        <option value="">全部状态</option>
        <option v-for="(label, code) in STATUS" :key="code" :value="code">{{ label }}</option>
      </select>
      <button type="submit">查询</button>
      <RouterLink class="wb-btn" to="/community/posts/new">写新帖子</RouterLink>
      <span class="filter-total">共 {{ total }} 条</span>
    </form>

    <p v-if="loading" class="wb-loading">正在读取…</p>

    <section v-else class="panel">
      <table class="wb-table">
        <thead><tr><th>标题</th><th>分类</th><th>状态</th><th>互动</th><th>更新时间</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id">
            <td><RouterLink :to="`/community/posts/${row.id}`">{{ row.title }}</RouterLink></td>
            <td class="muted">{{ CATEGORY[row.category] ?? row.category }}</td>
            <td><span class="tag" :class="{ 'tag-off': !['PUBLISHED'].includes(row.status) }">{{ STATUS[row.status] ?? row.status }}</span></td>
            <td class="muted">{{ row.likeCount ?? 0 }} 赞 · {{ row.commentCount ?? 0 }} 评论</td>
            <td class="muted">{{ row.updatedAt?.slice(0, 16).replace('T', ' ') ?? '—' }}</td>
            <td class="row-links">
              <RouterLink :to="`/community/posts/${row.id}`">查看</RouterLink>
              <RouterLink v-if="canEdit(row)" :to="`/community/posts/${row.id}/edit`">编辑</RouterLink>
              <button v-if="row.status === 'DRAFT'" type="button" class="link-btn" :disabled="busyId === row.id" @click="submit(row)">提交审核</button>
              <button v-if="['DRAFT', 'OFFLINE'].includes(row.status)" type="button" class="link-btn danger" :disabled="busyId === row.id" @click="remove(row)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="6" class="panel-empty">还没有发布过帖子，去社区写一篇吧。</td></tr>
        </tbody>
      </table>
      <div class="pager">
        <span>共 {{ total }} 条 · 第 {{ page }} 页</span>
        <button type="button" :disabled="page <= 1" @click="load(page - 1)">上一页</button>
        <button type="button" :disabled="page * pageSize >= total" @click="load(page + 1)">下一页</button>
      </div>
    </section>
  </div>
</template>
