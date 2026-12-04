<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
const groups = [
  {
    title: '社区互动',
    icon: '💬',
    entries: [
      { title: '社区帖子', desc: '浏览、发布、评论与点赞', path: '/community/posts' },
      { title: '发布帖子', desc: '分享观察笔记与科普内容', path: '/community/posts/new' },
      { title: '专家问答', desc: '提问、分派与答复', path: '/community/expert-questions' },
      { title: '专家目录', desc: '浏览平台认证专家', path: '/community/experts' },
      { title: '申请专家', desc: '提交专家资格申请', path: '/community/expert-apply' },
    ]
  },
  {
    title: '内容治理',
    icon: '🛡️',
    entries: [
      { title: '举报管理', desc: '查看与处理用户举报', path: '/community/reports' },
      { title: '内容审核', desc: '审核帖子与内容版本', path: '/community/content-reviews' },
      { title: '申请审核', desc: '审核专家资格申请', path: '/community/expert-applications' },
      { title: '专业复核', desc: '出具物种鉴定复核结论', path: '/community/verifications' },
    ]
  }
]
</script>

<template>
  <div class="community-home">
    <div class="banner">
      <h1>森知 · 社区</h1>
      <p>野生动植物识别与知识服务社区</p>
    </div>
    <div v-for="g in groups" :key="g.title" class="group">
      <h2 class="group-title">{{ g.icon }} {{ g.title }}</h2>
      <div class="grid">
        <div v-for="e in g.entries" :key="e.path" class="card" @click="router.push(e.path)">
          <div class="card-title">{{ e.title }}</div>
          <div class="card-desc">{{ e.desc }}</div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.community-home { padding: 24px; }
.banner { background: linear-gradient(135deg, #2b7a4b, #4caf7d); border-radius: 12px; padding: 32px 28px; margin-bottom: 28px; color: #fff; }
.banner h1 { margin: 0 0 8px; font-size: 28px; }
.banner p { margin: 0; opacity: .85; font-size: 14px; }
.group { margin-bottom: 28px; }
.group-title { font-size: 16px; color: #333; margin: 0 0 12px; }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 12px; }
.card { border: 1px solid #e5e5e5; border-radius: 8px; padding: 16px; cursor: pointer; transition: all .15s; background: #fff; }
.card:hover { border-color: #2b7a4b; box-shadow: 0 4px 12px rgba(43,122,75,.12); }
.card-title { font-weight: 600; color: #222; margin-bottom: 6px; }
.card-desc { font-size: 13px; color: #888; }
</style>
