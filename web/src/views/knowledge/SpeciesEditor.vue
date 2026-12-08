<script setup>
import { computed, inject, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { knowledge, write } from '../../api/knowledge/index.js'
import { flattenTaxa } from './utils.js'

// 物种新建/编辑共用一个组件：路由里有 id 就是编辑，没有就是新建。
const route = useRoute()
const router = useRouter()
const canReview = inject('knowledgeCanReview')
const isEdit = computed(() => Boolean(route.params.id))
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const taxonOptions = ref([])
const form = reactive({
  taxonId: '',
  nameZh: '',
  scientificName: '',
  category: 'ANIMAL',
  habitat: '',
  morphology: '',
  introduction: '',
  source: '',
  protectionLevel: '',
  reviewStatus: 'PENDING'
})

// 先加载分类下拉，再在编辑模式下把已有档案回填到表单。
async function load() {
  loading.value = true
  error.value = ''
  try {
    const tree = await knowledge('/taxa/tree')
    taxonOptions.value = flattenTaxa(tree).filter(item => item.rankCode === 'SPECIES')
    if (isEdit.value) {
      const item = await knowledge(`/species/${route.params.id}`)
      for (const key of Object.keys(form)) {
        if (item[key] != null) form[key] = item[key]
      }
      form.protectionLevel = item.protectionLevel || ''
    } else if (taxonOptions.value.length === 1) {
      // 只有一个种级分类时自动选中，减少一次操作。
      form.taxonId = taxonOptions.value[0].id
    }
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// 只有专家/管理员提交的 reviewStatus 才会生效；普通维护者的修改由后端自动转回待审核。
async function save() {
  saving.value = true
  error.value = ''
  try {
    if (!form.taxonId) throw new Error('请选择种级分类节点')
    const body = {
      taxonId: form.taxonId,
      nameZh: form.nameZh,
      scientificName: form.scientificName,
      category: form.category,
      habitat: form.habitat,
      morphology: form.morphology,
      introduction: form.introduction,
      source: form.source,
      protectionLevel: form.protectionLevel || null
    }
    if (canReview.value) body.reviewStatus = form.reviewStatus
    const result = isEdit.value
      ? await write(`/species/${route.params.id}`, 'PATCH', body)
      : await write('/species', 'POST', body)
    // 保存成功后跳到详情页，让用户看到最终状态。
    router.push(`/knowledge/species/${result.id}`)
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
      <RouterLink :to="isEdit ? `/knowledge/species/${route.params.id}` : '/knowledge/species'">← 返回</RouterLink>
    </div>
    <h2>{{ isEdit ? '编辑物种档案' : '新建物种档案' }}</h2>
    <p class="hint">物种必须挂在“种”级分类节点下，学名在平台内唯一。非专家修改会自动回到待审核状态。</p>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" role="status">正在读取分类与档案…</p>

    <form v-else class="resource-form" @submit.prevent="save">
      <label class="wide">种级分类
        <select v-model="form.taxonId" required>
          <option value="">请选择</option>
          <option v-for="item in taxonOptions" :key="item.id" :value="item.id">{{ item.nameZh }}（{{ item.scientificName }}）</option>
        </select>
        <span v-if="!taxonOptions.length" class="hint">还没有种级分类，请先在“分类树”中创建。</span>
      </label>
      <label>中文名<input v-model="form.nameZh" required maxlength="100" /></label>
      <label>学名<input v-model="form.scientificName" required maxlength="180" /></label>
      <label>类别
        <select v-model="form.category" required>
          <option value="ANIMAL">动物</option>
          <option value="PLANT">植物</option>
        </select>
      </label>
      <label>保护级别<input v-model="form.protectionLevel" maxlength="80" placeholder="有明确来源才填写" /></label>
      <label v-if="canReview">审核状态
        <select v-model="form.reviewStatus">
          <option value="PENDING">待审核</option>
          <option value="APPROVED">已通过</option>
          <option value="RETURNED">已退回</option>
        </select>
      </label>
      <label class="wide">生境<textarea v-model="form.habitat" required rows="3" maxlength="20000" /></label>
      <label class="wide">形态特征<textarea v-model="form.morphology" required rows="4" maxlength="20000" /></label>
      <label class="wide">简介<textarea v-model="form.introduction" required rows="4" maxlength="20000" /></label>
      <label class="wide">资料来源<textarea v-model="form.source" required rows="3" maxlength="20000" /></label>
      <div class="toolbar wide">
        <button :disabled="saving">{{ saving ? '保存中…' : '保存档案' }}</button>
        <RouterLink :to="isEdit ? `/knowledge/species/${route.params.id}` : '/knowledge/species'">取消</RouterLink>
      </div>
    </form>
  </div>
</template>
