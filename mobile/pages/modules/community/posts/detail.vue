<script setup>
import { ref, onMounted } from 'vue'
import { getPost, listComments, createComment, like, unlike, submitPost, deletePost, createReport, deleteComment } from '../../../../services/community/index.js'

const postId = ref('')
const post = ref(null)
const comments = ref([])
const commentText = ref('')
const liked = ref(false)

const categoryText = (c) => ({ NOTE: '观察笔记', SCIENCE: '科普分享', IDENTIFICATION: '求鉴定' }[c] || c)
const statusText = (s) => ({ DRAFT: '草稿', PENDING: '待审核', PUBLISHED: '已发布', RETURNED: '已退回', REJECTED: '已驳回', OFFLINE: '已下架' }[s] || s)
const statusClass = (s) => ({ DRAFT: 's-draft', PENDING: 's-pending', PUBLISHED: 's-published', RETURNED: 's-returned', REJECTED: 's-rejected', OFFLINE: 's-offline' }[s] || '')

function load() {
  getPost(postId.value).then(p => {
    post.value = p
    liked.value = p.liked === true
    return listComments(postId.value)
  }).then(c => {
    comments.value = c.items
  }).catch(e => {
    uni.showToast({ title: e.message, icon: 'none' })
  })
}

function addComment() {
  if (!commentText.value.trim()) return
  createComment(postId.value, { content: commentText.value }).then(() => {
    commentText.value = ''
    load()
  }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

function toggleLike() {
  const fn = liked.value ? unlike : like
  fn(postId.value).then(() => {
    liked.value = !liked.value
    getPost(postId.value).then(p => { post.value = p })
  }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

function doSubmit() {
  submitPost(postId.value).then(() => load()).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
}

function goEdit() {
  uni.navigateTo({ url: `/pages/modules/community/posts/edit?postId=${postId.value}` })
}

function doDelete() {
  uni.showModal({
    title: '删除帖子',
    content: '确定删除该帖子？删除后不可恢复',
    confirmText: '删除',
    confirmColor: '#e53935',
    success: (r) => {
      if (!r.confirm) return
      deletePost(postId.value).then(() => {
        uni.showToast({ title: '已删除', icon: 'success' })
        setTimeout(() => uni.navigateBack(), 600)
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

function doReportPost() {
  uni.showModal({
    title: '举报帖子',
    editable: true,
    placeholderText: '举报原因（必填）',
    success: (r) => {
      if (!r.confirm) return
      const reason = (r.content || '').trim()
      if (!reason) { uni.showToast({ title: '请填写举报原因', icon: 'none' }); return }
      createReport({ postId: postId.value, reason }).then(() => {
        uni.showToast({ title: '举报已提交', icon: 'success' })
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

function doReportComment(commentId) {
  uni.showModal({
    title: '举报评论',
    editable: true,
    placeholderText: '举报原因（必填）',
    success: (r) => {
      if (!r.confirm) return
      const reason = (r.content || '').trim()
      if (!reason) { uni.showToast({ title: '请填写举报原因', icon: 'none' }); return }
      createReport({ commentId, reason }).then(() => {
        uni.showToast({ title: '举报已提交', icon: 'success' })
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

function doDeleteComment(commentId) {
  uni.showModal({
    title: '删除评论',
    content: '确定删除该评论？',
    confirmColor: '#e53935',
    success: (r) => {
      if (!r.confirm) return
      deleteComment(commentId).then(() => {
        uni.showToast({ title: '已删除', icon: 'success' })
        load()
      }).catch(e => uni.showToast({ title: e.message, icon: 'none' }))
    }
  })
}

onMounted(() => {
  const pages = getCurrentPages()
  const cur = pages[pages.length - 1]
  postId.value = (cur.$page && cur.$page.options && cur.$page.options.postId) || cur.options?.postId || ''
  load()
})
</script>

<template>
  <view v-if="post" class="page">
    <view class="card">
      <text class="title">{{ post.title }}</text>
      <view class="meta">
        <text class="tag">{{ categoryText(post.category) }}</text>
        <text class="badge" :class="statusClass(post.status)">{{ statusText(post.status) }}</text>
      </view>
      <view class="stats">
        <text class="stat">👍 {{ post.likeCount }}</text>
        <text class="stat">💬 {{ post.commentCount }}</text>
      </view>
      <text class="body">{{ post.body }}</text>

      <view class="actions">
        <button size="mini" class="btn-like" :class="{ active: liked }" @click="toggleLike">{{ liked ? '已点赞 ❤️' : '点赞 🤍' }}</button>
        <button v-if="post.status==='DRAFT' && post.mine" size="mini" class="primary" @click="doSubmit">提交审核</button>
        <button v-if="post.mine" size="mini" class="btn-edit" @click="goEdit">编辑</button>
        <button v-if="post.mine" size="mini" class="btn-del" @click="doDelete">删除</button>
        <button v-if="!post.mine" size="mini" class="btn-report" @click="doReportPost">举报</button>
      </view>
    </view>

    <view class="card">
      <text class="section">评论 {{ comments.length }}</text>
      <view class="comment-input">
        <input v-model="commentText" placeholder="写下你的评论…" />
        <button size="mini" class="primary" @click="addComment">发表</button>
      </view>
      <view v-if="comments.length===0" class="empty">暂无评论，来抢沙发～</view>
      <view v-else class="comments">
        <view v-for="c in comments" :key="c.id" class="comment">
          <text class="c-content">{{ c.content }}</text>
          <view class="c-ops">
            <text v-if="c.mine" class="c-op danger" @click="doDeleteComment(c.id)">删除</text>
            <text v-if="!c.mine" class="c-op" @click="doReportComment(c.id)">举报</text>
          </view>
        </view>
      </view>
    </view>
  </view>
  <view v-else class="empty">加载中…</view>
</template>

<style scoped>
.page { padding: 24rpx; background: #f6f8f7; min-height: 100vh; }
.card { background: #fff; border-radius: 20rpx; padding: 28rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); margin-bottom: 24rpx; }
.title { font-size: 38rpx; font-weight: 700; color: #222; display: block; margin-bottom: 16rpx; }
.meta { display: flex; gap: 16rpx; align-items: center; margin-bottom: 16rpx; }
.tag { background: #e8f5e9; color: #2b7a4b; padding: 2rpx 14rpx; border-radius: 999rpx; font-size: 24rpx; }
.badge { font-size: 22rpx; padding: 2rpx 14rpx; border-radius: 999rpx; }
.s-draft { background: #eceff1; color: #607d8b; }
.s-pending { background: #fff3e0; color: #e67e22; }
.s-published { background: #e8f5e9; color: #2b7a4b; }
.s-returned { background: #e3f2fd; color: #1976d2; }
.s-rejected { background: #ffebee; color: #e53935; }
.s-offline { background: #eceff1; color: #607d8b; }
.stats { display: flex; gap: 24rpx; color: #888; font-size: 26rpx; margin-bottom: 20rpx; }
.body { font-size: 30rpx; line-height: 1.7; display: block; margin-bottom: 24rpx; white-space: pre-wrap; color: #333; }
.actions { display: flex; gap: 16rpx; }
.btn-like { background: #f5f5f5; color: #666; border-radius: 999rpx; }
.btn-like.active { background: #ffecec; color: #e53935; }
.btn-edit { background: #e8f5e9; color: #2b7a4b; border-radius: 999rpx; }
.btn-del { background: #fff; color: #e53935; border: 1rpx solid #e53935; border-radius: 999rpx; }
.btn-report { background: #fff; color: #b8860b; border: 1rpx solid #b8860b; border-radius: 999rpx; }
.primary { background: #2b7a4b; color: #fff; border-radius: 999rpx; }
.section { font-weight: 600; font-size: 30rpx; color: #222; display: block; margin-bottom: 16rpx; }
.comment-input { display: flex; gap: 12rpx; margin-bottom: 20rpx; }
.comment-input input { flex: 1; background: #f7f8fa; border-radius: 999rpx; padding: 12rpx 24rpx; font-size: 28rpx; }
.comments { display: flex; flex-direction: column; gap: 12rpx; }
.comment { background: #f7f8fa; border-radius: 12rpx; padding: 20rpx; }
.c-content { font-size: 28rpx; color: #333; line-height: 1.6; }
.c-ops { display: flex; justify-content: flex-end; gap: 24rpx; margin-top: 8rpx; }
.c-op { font-size: 24rpx; color: #999; }
.c-op.danger { color: #e53935; }
.empty { color: #999; padding: 40rpx; text-align: center; font-size: 26rpx; }
</style>
