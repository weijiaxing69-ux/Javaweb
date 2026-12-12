<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { knowledge, write } from '../../api/knowledge/index.js'
import { articleStatusLabels, dateText } from './utils.js'

// 文章详情：阅读正文；作者可以编辑、提交审核、删除。
const route = useRoute()
const router = useRouter()
const article = ref(null)
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    article.value = await knowledge(`/articles/${route.params.id}`)
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// 提交审核是单独的 POST 接口，成功后会改变文章状态，因此重新赋值整个对象。
async function submit() {
  if (!confirm('确认提交该文章进入审核？提交后审核完成前不能再修改。')) return
  saving.value = true
  error.value = ''
  try {
    article.value = await write(`/articles/${article.value.id}/submit`, 'POST')
    notice.value = '文章已提交审核'
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 删除后返回列表；后端使用逻辑删除，历史记录仍保留。
async function remove() {
  if (!confirm(`确认删除文章“${article.value.title}”？`)) return
  saving.value = true
  error.value = ''
  try {
    await write(`/articles/${article.value.id}`, 'DELETE')
    router.push('/knowledge/articles')
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="kn-panel">
    <div class="toolbar">
      <RouterLink to="/knowledge/articles">← 返回科普文章</RouterLink>
      <template v-if="article">
        <RouterLink v-if="article.canEdit" class="button" :to="`/knowledge/articles/${article.id}/edit`">编辑</RouterLink>
        <button v-if="article.canEdit && ['DRAFT', 'RETURNED'].includes(article.status)" :disabled="saving" @click="submit">提交审核</button>
        <button v-if="article.canEdit" class="danger" :disabled="saving" @click="remove">删除</button>
      </template>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" role="status">正在读取文章…</p>

    <article v-else-if="article" class="article-body">
      <span class="badge" :class="'status-' + String(article.status).toLowerCase()">{{ articleStatusLabels[article.status] || article.status }}</span>
      <h2>{{ article.title }}</h2>
      <p class="hint">作者编号 {{ article.authorId }} · 更新于 {{ dateText(article.updatedAt) }}</p>
      <div class="pre article-text">{{ article.body }}</div>
      <p class="source">资料来源：{{ article.source }}</p>
    </article>
    <p v-else class="empty">文章不存在或尚未发布。</p>
  </div>
</template>
