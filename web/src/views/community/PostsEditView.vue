<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getPost, updatePost } from '../../api/community'

const route = useRoute()
const router = useRouter()
const postId = route.params.postId
const form = ref({ title: '', body: '' })
const submitting = ref(false)

async function load() {
  const data = await getPost(postId)
  form.value = { title: data.title || '', body: data.body || '' }
}

async function submit() {
  if (!form.value.title.trim()) return alert('请填写标题')
  submitting.value = true
  try {
    await updatePost(postId, form.value)
    router.push(`/community/posts/${postId}`)
  } catch (e) { alert(e.message) }
  finally { submitting.value = false }
}

onMounted(load)
</script>

<template>
  <div class="form-page">
    <BackLink to="/community/posts" label="返回帖子列表" />
    <h2>编辑帖子</h2>
    <p class="hint">修改公开帖子会生成新版本，需重新审核后才公开。</p>
    <div class="form">
      <label>标题</label>
      <input v-model="form.title" placeholder="标题" />
      <label>正文</label>
      <textarea v-model="form.body" rows="10" placeholder="正文内容"></textarea>
      <div class="actions">
        <button @click="router.back()">取消</button>
        <button class="primary" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '保存为新版本' }}</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.form-page { padding: 24px; max-width: 640px; }
.hint { color: #b8860b; margin-bottom: 16px; }
.form { display: flex; flex-direction: column; gap: 8px; }
label { font-weight: 600; margin-top: 8px; }
input, textarea { padding: 8px; }
.actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
button { padding: 8px 16px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
button.primary:disabled { opacity: .5; }
</style>
