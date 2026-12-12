<script setup>
import { computed } from 'vue'
import { authState } from '../../state/auth.js'

const user = computed(() => authState.user)

const interaction = computed(() => [
  { title: '社区帖子', desc: '浏览公开观察笔记与科普分享', to: '/community/posts' },
  { title: '发布帖子', desc: '分享观察笔记与科普内容', to: '/community/posts/new', auth: true },
  { title: '专家问答', desc: '公开问答、分派与答复', to: '/community/expert-questions' },
  { title: '专家目录', desc: '浏览平台认证专家', to: '/community/experts' },
  { title: '申请专家', desc: '提交专家资格申请', to: '/community/expert-apply', auth: true }
])

// 内容治理（举报、审核、复核）统一放到系统管理工作台，社区前台不再展示管理入口。

function target(entry) {
  return entry.auth && !user.value ? { path: '/login', query: { redirect: entry.to } } : entry.to
}
</script>

<template>
  <div class="community-home">
    <header class="community-head">
      <div>
        <p class="eyebrow">COMMUNITY</p>
        <h1>社区与专家协作</h1>
        <p class="page-desc">公开分享自然观察，也可以在社区里向认证专家求证鉴定结论。</p>
      </div>
      <RouterLink v-if="user" class="wb-btn" to="/community/posts/new">发布帖子</RouterLink>
      <RouterLink v-else class="wb-btn" :to="{ path: '/login', query: { redirect: '/community/posts/new' } }">登录后发布</RouterLink>
    </header>

    <section class="community-group">
      <h2>社区互动</h2>
      <div class="community-cards">
        <RouterLink v-for="entry in interaction" :key="entry.to" class="community-card" :to="target(entry)">
          <strong>{{ entry.title }}</strong>
          <span>{{ entry.desc }}</span>
          <em>进入 →</em>
        </RouterLink>
      </div>
    </section>

    <p v-if="!user" class="community-note">游客可以浏览公开帖子与问答；登录后可以发帖、评论、提问与申请专家认证。</p>
  </div>
</template>
