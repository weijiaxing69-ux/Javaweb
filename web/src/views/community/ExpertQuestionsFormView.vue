<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { createQuestion } from '../../api/community'

const router = useRouter()
const form = ref({ title: '', background: '' })
const submitting = ref(false)

async function submit() {
  if (!form.value.title.trim()) return alert('请填写标题')
  if (!form.value.background.trim()) return alert('请填写背景描述')
  submitting.value = true
  try {
    const data = await createQuestion(form.value)
    router.push(`/community/expert-questions/${data.id}`)
  } catch (e) { alert(e.message) }
  finally { submitting.value = false }
}
</script>

<template>
  <div class="form-page">
    <h2>向专家提问</h2>
    <div class="form">
      <label>标题</label>
      <input v-model="form.title" placeholder="问题标题" />
      <label>背景描述</label>
      <textarea v-model="form.background" rows="8" placeholder="详细描述你的问题背景"></textarea>
      <div class="actions">
        <button @click="router.back()">取消</button>
        <button class="primary" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '提交问题' }}</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.form-page { padding: 24px; max-width: 640px; }
.form { display: flex; flex-direction: column; gap: 8px; }
label { font-weight: 600; margin-top: 8px; }
input, textarea { padding: 8px; }
.actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
button { padding: 8px 16px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
button.primary:disabled { opacity: .5; }
</style>
