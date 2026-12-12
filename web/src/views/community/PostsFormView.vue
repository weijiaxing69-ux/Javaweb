<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { createPost } from '../../api/community'

const router = useRouter()
const form = ref({ category: 'NOTE', title: '', body: '' })
const submitting = ref(false)

async function submit() {
  if (!form.value.title.trim()) return alert('请填写标题')
  if (!form.value.body.trim()) return alert('请填写正文')
  submitting.value = true
  try {
    const data = await createPost(form.value)
    router.push(`/community/posts/${data.id}`)
  } catch (e) { alert(e.message) }
  finally { submitting.value = false }
}
</script>

<template>
  <div class="form-page">
    <BackLink to="/community/posts" label="返回帖子列表" />
    <h2>发布帖子</h2>
    <div class="form">
      <label>分类</label>
      <select v-model="form.category">
        <option value="NOTE">观察笔记</option>
        <option value="SCIENCE">科普分享</option>
        <option value="IDENTIFICATION">求鉴定</option>
      </select>
      <label>标题</label>
      <input v-model="form.title" placeholder="标题" />
      <label>正文</label>
      <textarea v-model="form.body" rows="10" placeholder="正文内容"></textarea>
      <div class="actions">
        <button @click="router.back()">取消</button>
        <button class="primary" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '提交草稿' }}</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.form-page { padding: 24px; max-width: 640px; }
.form { display: flex; flex-direction: column; gap: 8px; }
label { font-weight: 600; margin-top: 8px; }
input, select, textarea { padding: 8px; }
.actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
button { padding: 8px 16px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
button.primary:disabled { opacity: .5; cursor: not-allowed; }
</style>
