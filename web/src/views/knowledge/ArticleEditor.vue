<script setup>
import { computed, inject, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { knowledge, write } from '../../api/knowledge/index.js'
import { articleStatusLabels } from './utils.js'

// 科普文章新建/编辑共用组件。保存后由后端决定状态：
// 新文章是草稿；已发布文章被修改会重新进入待审核。
const route = useRoute()
const router = useRouter()
const session = inject('knowledgeSession')
const isEdit = computed(() => Boolean(route.params.id))
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const form = reactive({ title: '', body: '', source: '', status: 'DRAFT' })

async function load() {
  loading.value = true
  error.value = ''
  try {
    if (isEdit.value) {
      const item = await knowledge(`/articles/${route.params.id}`)
      // 后端返回 canEdit，前端不自行推断作者/管理员权限。
      if (!item.canEdit) throw new Error('无权编辑该文章')
      Object.assign(form, {
        title: item.title,
        body: item.body,
        source: item.source,
        status: item.status
      })
    }
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  error.value = ''
  try {
    const body = { title: form.title, body: form.body, source: form.source }
    // 只有管理员能直接指定文章状态；普通作者提交后走审核流程。
    if (session.value?.admin) body.status = form.status
    const result = isEdit.value
      ? await write(`/articles/${route.params.id}`, 'PATCH', body)
      : await write('/articles', 'POST', body)
    router.push(`/knowledge/articles/${result.id}`)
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
      <RouterLink :to="isEdit ? `/knowledge/articles/${route.params.id}` : '/knowledge/articles'">← 返回</RouterLink>
    </div>
    <h2>{{ isEdit ? '编辑科普文章' : '写科普文章' }}</h2>
    <p class="hint">保存后为草稿。已发布文章被修改后会重新进入待审核状态，审核通过后再次公开。</p>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" role="status">正在读取文章…</p>

    <form v-else class="resource-form" @submit.prevent="save">
      <label class="wide">标题<input v-model="form.title" required maxlength="200" /></label>
      <label v-if="session?.admin">文章状态
        <select v-model="form.status">
          <option v-for="(label, value) of articleStatusLabels" :key="value" :value="value">{{ label }}</option>
        </select>
      </label>
      <label class="wide">正文<textarea v-model="form.body" required rows="16" maxlength="20000" /></label>
      <label class="wide">资料来源<textarea v-model="form.source" required rows="3" maxlength="20000" /></label>
      <div class="toolbar wide">
        <button :disabled="saving">{{ saving ? '保存中…' : '保存' }}</button>
        <RouterLink :to="isEdit ? `/knowledge/articles/${route.params.id}` : '/knowledge/articles'">取消</RouterLink>
      </div>
    </form>
  </div>
</template>
