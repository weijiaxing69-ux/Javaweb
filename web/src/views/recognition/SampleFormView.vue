<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { uploadFile } from '../../api/recognition/files.js'
import { createSample, getSample, updateSample } from '../../api/recognition/samples.js'
import { knowledge } from '../../api/knowledge/index.js'
import { fieldwork } from '../../api/fieldwork/index.js'
import BackLink from '../../components/common/BackLink.vue'

const route = useRoute()
const router = useRouter()
const editing = computed(() => Boolean(route.params.sampleId))
const file = ref(null)
const current = ref(null)
const busy = ref(false)
const error = ref('')
const speciesOptions = ref([])
const workAreas = ref([])
const form = reactive({
  speciesId: '',
  workAreaId: '',
  collectedAt: '',
  visibility: 'PRIVATE'
})

/** 物种和作业区都改用中文下拉，避免用户手填编号。 */
async function loadOptions() {
  try {
    speciesOptions.value = await knowledge('/species/options')
  } catch {
    speciesOptions.value = []
  }
  try {
    const page = await fieldwork('/work-areas?pageSize=100')
    workAreas.value = page.items ?? []
  } catch {
    workAreas.value = []
  }
}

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

onMounted(() => {
  load()
  loadOptions()
})
</script>

<template>
  <div class="page-narrow">
    <BackLink to="/recognition/samples" label="返回样本列表" />

    <header class="page-head">
      <p class="eyebrow">SAMPLE</p>
      <h1>{{ editing ? '编辑样本' : '上传并新建样本' }}</h1>
      <p class="page-desc">上传一张图片或一段音频，填写物种与采集信息；物种不确定时留空，后续可再鉴定。</p>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>

    <form class="form-grid" @submit.prevent="save">
      <h2 class="form-section-title">媒体文件</h2>
      <label v-if="!editing" class="full">
        图片或音频
        <input accept="image/jpeg,image/png,image/webp,image/gif,audio/mpeg,audio/wav" type="file" @change="file = $event.target.files[0]">
        <span class="form-note">最大 20MB；支持 JPEG、PNG、WEBP、GIF、MP3、WAV</span>
      </label>

      <h2 class="form-section-title">采集信息</h2>
      <label>
        物种
        <select v-model="form.speciesId">
          <option value="">待鉴定（暂时不确定物种）</option>
          <option v-for="species in speciesOptions" :key="species.id" :value="species.id">{{ species.nameZh }}</option>
        </select>
        <span class="form-note">物种列表来自图鉴已通过审核的物种</span>
      </label>
      <label>
        作业区
        <select v-model="form.workAreaId">
          <option value="">不关联作业区</option>
          <option v-for="area in workAreas" :key="area.id" :value="String(area.id)">{{ area.name }}</option>
        </select>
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

      <p v-if="editing && current" class="form-note">当前媒体：{{ current.mediaType === 'AUDIO' ? '音频' : '图像' }}，样本编号 #{{ current.sampleId }}</p>

      <div class="actions">
        <button :disabled="busy" type="submit">{{ busy ? '提交中…' : '保存样本' }}</button>
      </div>
    </form>
  </div>
</template>
