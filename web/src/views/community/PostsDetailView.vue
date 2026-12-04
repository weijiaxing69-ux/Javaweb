<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getPost, listComments, createComment, like, unlike, submitPost, deletePost, createReport, deleteComment } from '../../api/community'

const route = useRoute()
const router = useRouter()
const postId = route.params.postId
const post = ref(null)
const comments = ref([])
const commentText = ref('')
const liked = ref(false)

async function load() {
  post.value = await getPost(postId)
  liked.value = post.value.liked === true
  const data = await listComments(postId)
  comments.value = data.items
}

async function addComment() {
  if (!commentText.value.trim()) return
  await createComment(postId, { content: commentText.value })
  commentText.value = ''
  load()
}

async function toggleLike() {
  if (liked.value) { await unlike(postId); liked.value = false }
  else { await like(postId); liked.value = true }
  post.value = await getPost(postId)
}

async function doDelete() {
  if (!confirm('确定删除该帖子？删除后不可恢复')) return
  try {
    await deletePost(postId)
    router.push('/community/posts')
  } catch (e) { alert(e.message) }
}

async function doReportPost() {
  const reason = prompt('举报原因（必填）')
  if (!reason || !reason.trim()) return
  try {
    await createReport({ postId, reason: reason.trim() })
    alert('举报已提交，管理员将尽快处理')
  } catch (e) { alert(e.message) }
}

async function doReportComment(commentId) {
  const reason = prompt('举报原因（必填）')
  if (!reason || !reason.trim()) return
  try {
    await createReport({ commentId, reason: reason.trim() })
    alert('举报已提交，管理员将尽快处理')
  } catch (e) { alert(e.message) }
}

async function doDeleteComment(commentId) {
  if (!confirm('确定删除该评论？')) return
  try {
    await deleteComment(commentId)
    load()
  } catch (e) { alert(e.message) }
}

onMounted(load)
</script>

<template>
  <div v-if="post" class="detail">
    <h2>{{ post.title }}</h2>
    <div class="meta">
      <span class="tag">{{ post.category }}</span>
      <span>👍 {{ post.likeCount }}</span>
      <span>💬 {{ post.commentCount }}</span>
      <span class="status">{{ post.status }}</span>
    </div>
    <div class="body">{{ post.body }}</div>
    <div class="actions">
      <button @click="toggleLike">{{ liked ? '取消点赞' : '点赞' }}</button>
      <button v-if="post.status==='DRAFT' && post.mine" class="primary" @click="submitPost(postId);load()">提交审核</button>
      <button v-if="post.mine" class="secondary" @click="router.push(`/community/posts/${postId}/edit`)">编辑</button>
      <button v-if="post.mine" class="danger" @click="doDelete">删除</button>
      <button v-if="!post.mine" class="report" @click="doReportPost">举报</button>
    </div>

    <hr />
    <h3>评论</h3>
    <div class="comment-input">
      <input v-model="commentText" placeholder="写下你的评论…" @keyup.enter="addComment" />
      <button @click="addComment">发表</button>
    </div>
    <div v-if="comments.length===0" class="empty">暂无评论</div>
    <div v-else class="comments">
      <div v-for="c in comments" :key="c.id" class="comment">
        <div class="comment-content">{{ c.content }}</div>
        <div class="comment-ops">
          <button v-if="c.mine" class="link danger" @click="doDeleteComment(c.id)">删除</button>
          <button v-if="!c.mine" class="link" @click="doReportComment(c.id)">举报</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.detail { padding: 16px; }
.meta { display: flex; gap: 12px; color: #888; margin-bottom: 12px; }
.tag { background: #e8f5e9; color: #2b7a4b; padding: 1px 6px; border-radius: 3px; }
.body { line-height: 1.7; margin-bottom: 16px; white-space: pre-wrap; }
.actions { display: flex; gap: 8px; margin-bottom: 16px; }
button { padding: 6px 12px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
button.secondary { background: #fff; color: #2b7a4b; border: 1px solid #2b7a4b; border-radius: 4px; }
button.danger { background: #fff; color: #e53935; border: 1px solid #e53935; border-radius: 4px; }
.comment-input { display: flex; gap: 8px; margin-bottom: 12px; }
.comment-input input { flex: 1; padding: 6px 8px; }
.comments { display: flex; flex-direction: column; gap: 8px; }
.comment { border-bottom: 1px solid #eee; padding: 8px 0; }
.comment-content { line-height: 1.6; margin-bottom: 4px; }
.comment-ops { display: flex; gap: 12px; }
button.link { background: none; border: none; padding: 0; font-size: 12px; color: #888; cursor: pointer; }
button.link.danger { color: #e53935; }
button.report { background: #fff; color: #b8860b; border: 1px solid #b8860b; border-radius: 4px; }
.empty { color: #999; padding: 16px; }
</style>
