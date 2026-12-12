<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getPost, listComments, createComment, like, unlike, submitPost, deletePost, createReport, deleteComment } from '../../api/community'
import BackLink from '../../components/common/BackLink.vue'

const CATEGORY = { NOTE: '观察笔记', SCIENCE: '科普分享', IDENTIFICATION: '求鉴定' }
const STATUS = { DRAFT: '草稿', PENDING: '待审核', PUBLISHED: '已发布', RETURNED: '退回修改', OFFLINE: '已下架' }

const route = useRoute()
const router = useRouter()
const postId = route.params.postId
const post = ref(null)
const comments = ref([])
const commentText = ref('')
const liked = ref(false)
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')

const canInteract = computed(() => post.value?.status === 'PUBLISHED')

async function load() {
  loading.value = true
  error.value = ''
  try {
    post.value = await getPost(postId)
    liked.value = post.value.liked === true
    const data = await listComments(postId)
    comments.value = data.items ?? []
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

async function addComment() {
  if (!commentText.value.trim() || saving.value) return
  saving.value = true
  error.value = ''
  try {
    await createComment(postId, { content: commentText.value.trim() })
    commentText.value = ''
    notice.value = '评论已发表'
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    saving.value = false
  }
}

async function toggleLike() {
  if (saving.value) return
  saving.value = true
  error.value = ''
  try {
    if (liked.value) await unlike(postId)
    else await like(postId)
    liked.value = !liked.value
    post.value = await getPost(postId)
  } catch (exception) {
    error.value = exception.message
  } finally {
    saving.value = false
  }
}

async function doSubmit() {
  if (!confirm('提交后进入审核，审核期间不能修改公开版本。确认提交？')) return
  saving.value = true
  error.value = ''
  try {
    await submitPost(postId)
    notice.value = '已提交审核'
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    saving.value = false
  }
}

async function doDelete() {
  if (!confirm('确定删除该帖子？删除后不可恢复')) return
  try {
    await deletePost(postId)
    router.push('/community/posts')
  } catch (exception) {
    error.value = exception.message
  }
}

async function doReportPost() {
  const reason = prompt('举报原因（必填）')
  if (!reason || !reason.trim()) return
  try {
    await createReport({ postId: Number(postId), reason: reason.trim() })
    notice.value = '举报已提交，管理员将尽快处理'
  } catch (exception) {
    error.value = exception.message
  }
}

async function doReportComment(commentId) {
  const reason = prompt('举报原因（必填）')
  if (!reason || !reason.trim()) return
  try {
    await createReport({ commentId, reason: reason.trim() })
    notice.value = '举报已提交，管理员将尽快处理'
  } catch (exception) {
    error.value = exception.message
  }
}

async function doDeleteComment(commentId) {
  if (!confirm('确定删除该评论？')) return
  try {
    await deleteComment(commentId)
    await load()
  } catch (exception) {
    error.value = exception.message
  }
}

onMounted(load)
</script>

<template>
  <div class="page-narrow">
    <BackLink to="/community/posts" label="返回帖子列表" />

    <p v-if="loading" class="wb-loading">正在读取…</p>
    <p v-else-if="error && !post" class="error" role="alert">{{ error }}</p>

    <template v-if="post">
      <header class="page-head">
        <p class="eyebrow">POST #{{ post.id }}</p>
        <h1>{{ post.title }}</h1>
        <div class="post-meta">
          <span class="tag">{{ CATEGORY[post.category] ?? post.category }}</span>
          <span class="tag" :class="{ 'tag-off': post.status !== 'PUBLISHED' }">{{ STATUS[post.status] ?? post.status }}</span>
          <span>{{ post.likeCount ?? 0 }} 赞 · {{ post.commentCount ?? 0 }} 评论</span>
        </div>
      </header>

      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-if="notice" class="success" role="status">{{ notice }}</p>

      <article class="panel post-body">{{ post.body }}</article>

      <div class="row-links">
        <button type="button" class="link-btn" :disabled="!canInteract || saving" @click="toggleLike">
          {{ liked ? '取消点赞' : '点赞' }}
        </button>
        <button v-if="post.mine && post.status === 'DRAFT'" type="button" class="link-btn" :disabled="saving" @click="doSubmit">提交审核</button>
        <RouterLink v-if="post.mine && post.status !== 'PENDING'" class="link-btn" :to="`/community/posts/${postId}/edit`">编辑</RouterLink>
        <button v-if="post.mine" type="button" class="link-btn danger" @click="doDelete">删除</button>
        <button v-if="!post.mine" type="button" class="link-btn" @click="doReportPost">举报</button>
      </div>

      <p v-if="!canInteract" class="form-hint">该帖子当前为「{{ STATUS[post.status] ?? post.status }}」，通过审核后才能点赞和评论。</p>

      <section class="panel">
        <header class="panel-head"><h2>评论</h2><span>{{ comments.length }} 条</span></header>
        <form class="comment-form" @submit.prevent="addComment">
          <input v-model="commentText" placeholder="写下你的评论…" :disabled="!canInteract || saving" maxlength="500" />
          <button type="submit" :disabled="!canInteract || saving || !commentText.trim()">发表</button>
        </form>
        <ul class="comment-list">
          <li v-for="comment in comments" :key="comment.id">
            <div class="comment-meta">
              <strong>{{ comment.authorName || (comment.mine ? '我' : '用户') }}</strong>
              <span v-if="comment.mine" class="tag">我</span>
              <span class="muted">{{ comment.createdAt?.slice(0, 16).replace('T', ' ') ?? '' }}</span>
            </div>
            <p>{{ comment.content }}</p>
            <div class="row-links">
              <button v-if="comment.mine" type="button" class="link-btn danger" @click="doDeleteComment(comment.id)">删除</button>
              <button v-else type="button" class="link-btn" @click="doReportComment(comment.id)">举报</button>
            </div>
          </li>
          <li v-if="!comments.length" class="panel-empty">暂无评论</li>
        </ul>
      </section>
    </template>
  </div>
</template>
