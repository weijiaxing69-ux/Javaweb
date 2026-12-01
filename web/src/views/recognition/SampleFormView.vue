<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { uploadFile } from '../../api/recognition/files.js'
import { createSample, getSample, updateSample } from '../../api/recognition/samples.js'

const route = useRoute()
const router = useRouter()
const editing = computed(() => Boolean(route.params.sampleId))
const file = ref(null)
const current = ref(null)
const busy = ref(false)
const error = ref('')
const form = reactive({
  speciesId: '',
  workAreaId: '',
  collectedAt: '',
  visibility: 'PRIVATE'
})

async function load() {
  if (!editing.value) return
  try {
    current.value = await getSample(route.params.sampleId)
    form.speciesId = current.value.speciesId || ''
    form.workAreaId = current.value.workAreaId || ''
    form.collectedAt = current.value.collectedAt ? current.value.collectedAt.slice(0, 16) : ''
    form.visibility = current.value.visibility
  } catch (cause) {
    error.value = cause.message
  }
}

async function save() {
  busy.value = true
  error.value = ''
  try {
    const payload = {
      speciesId: form.speciesId,
      workAreaId: form.workAreaId,
      collectedAt: form.collectedAt ? `${form.collectedAt}:00` : '',
      visibility: form.visibility
    }
    let saved
    if (editing.value) {
      saved = await updateSample(route.params.sampleId, payload)
    } else {
      if (!file.value) throw new Error('请选择要上传的图片或音频')
      const uploaded = await uploadFile(file.value)
      saved = await createSample({ fileId: uploaded.fileId, ...payload })
    }
    router.push(`/recognition/samples/${saved.sampleId}`)
  } catch (cause) {
    error.value = cause.message
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <p><RouterLink to="/recognition/samples">← 返回样本列表</RouterLink></p>
  <h1>{{ editing ? '编辑样本' : '上传并新建样本' }}</h1>
  <p v-if="error" class="error">{{ error }}</p>
  <form class="form-grid" @submit.prevent="save">
    <label v-if="!editing">图片或音频
      <input accept="image/jpeg,image/png,image/webp,image/gif,audio/mpeg,audio/wav" type="file" @change="file = $event.target.files[0]">
      <small class="muted">最大 20MB；JPEG、PNG、WEBP、GIF、MP3、WAV</small>
    </label>
    <label>物种 ID
      <input v-model="form.speciesId" inputmode="numeric" placeholder="留空表示待鉴定">
    </label>
    <label>作业区 ID
      <input v-model="form.workAreaId" inputmode="numeric" placeholder="可空">
    </label>
    <label>采集时间
      <input v-model="form.collectedAt" type="datetime-local">
    </label>
    <label>可见范围
      <select v-model="form.visibility">
        <option value="PRIVATE">仅自己</option>
        <option value="ORG">同单位</option>
        <option value="PUBLIC">公开（审核后）</option>
      </select>
    </label>
    <div class="actions">
      <button :disabled="busy" type="submit">{{ busy ? '提交中…' : '保存样本' }}</button>
      <RouterLink to="/recognition/samples">取消</RouterLink>
    </div>
  </form>
  <p v-if="editing && current" class="muted">当前媒体：{{ current.mediaType }}，样本编号 {{ current.sampleId }}</p>
</template>
