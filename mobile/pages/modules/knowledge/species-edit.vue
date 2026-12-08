<script setup>
import { computed, reactive, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { knowledge } from '../../../services/knowledge/index.js'

// 移动端物种维护：专家/管理员新建或编辑档案，保存后返回维护页。
const id = ref('')
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const session = ref(null)
const taxonOptions = ref([])
const taxonIndex = ref(-1)
const categories = ['ANIMAL', 'PLANT']
const categoryLabels = ['动物', '植物']
const reviewStatuses = ['PENDING', 'APPROVED', 'RETURNED']
const reviewLabels = ['待审核', '已通过', '已退回']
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

const taxonLabels = computed(() => taxonOptions.value.map(item => `${item.nameZh}（${item.scientificName}）`))
const taxonPickerValue = computed(() => (taxonIndex.value < 0 ? 0 : taxonIndex.value))
const categoryIndex = computed(() => Math.max(0, categories.indexOf(form.category)))
const reviewIndex = computed(() => Math.max(0, reviewStatuses.indexOf(form.reviewStatus)))
const canReview = computed(() => Boolean(session.value && (session.value.admin || session.value.roles?.includes('EXPERT'))))

function flatten(nodes, rows = []) {
  for (const node of nodes || []) {
    rows.push(node)
    flatten(node.children, rows)
  }
  return rows
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [tree, current, currentSession] = await Promise.all([
      knowledge('/taxa/tree'),
      id.value ? knowledge(`/species/${id.value}`) : Promise.resolve(null),
      knowledge('/session')
    ])
    session.value = currentSession
    if (!canReview.value) throw new Error('仅专家或系统管理员可以维护物种')
    taxonOptions.value = flatten(tree).filter(item => item.rankCode === 'SPECIES')
    if (current) {
      for (const key of Object.keys(form)) {
        if (current[key] != null) form[key] = current[key]
      }
      form.protectionLevel = current.protectionLevel || ''
      form.reviewStatus = current.reviewStatus || 'PENDING'
      taxonIndex.value = taxonOptions.value.findIndex(item => String(item.id) === String(form.taxonId))
    } else if (taxonOptions.value.length === 1) {
      taxonIndex.value = 0
      form.taxonId = taxonOptions.value[0].id
    }
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

function pickTaxon(event) {
  const index = Number(event.detail.value)
  taxonIndex.value = index
  form.taxonId = taxonOptions.value[index]?.id || ''
}

function pickCategory(event) {
  form.category = categories[Number(event.detail.value)] || 'ANIMAL'
}

function pickReview(event) {
  form.reviewStatus = reviewStatuses[Number(event.detail.value)] || 'PENDING'
}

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
      protectionLevel: form.protectionLevel || null,
      reviewStatus: form.reviewStatus
    }
    if (id.value) await knowledge(`/species/${id.value}`, 'PATCH', body)
    else await knowledge('/species', 'POST', body)
    uni.showToast({ title: '已保存', icon: 'success' })
    uni.navigateBack()
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

onLoad(options => {
  id.value = options?.id || ''
  load()
})
</script>

<template>
  <view class="page">
    <view class="title">{{ id ? '编辑物种档案' : '新建物种档案' }}</view>
    <view v-if="error" class="error">{{ error }}</view>
    <view v-if="loading" class="hint">正在读取分类与档案…</view>

    <template v-else>
      <view class="panel">
        <view class="label">种级分类</view>
        <picker mode="selector" :range="taxonLabels" :value="taxonPickerValue" @change="pickTaxon">
          <view class="picker">{{ taxonIndex >= 0 ? taxonLabels[taxonIndex] : '请选择种级分类' }}</view>
        </picker>
        <view v-if="!taxonOptions.length" class="hint">还没有种级分类，请先在桌面端“分类树”中创建。</view>

        <view class="label">中文名</view>
        <input v-model="form.nameZh" maxlength="100" placeholder="例如：大熊猫" />

        <view class="label">学名</view>
        <input v-model="form.scientificName" maxlength="180" placeholder="例如：Ailuropoda melanoleuca" />

        <view class="label">类别</view>
        <picker mode="selector" :range="categoryLabels" :value="categoryIndex" @change="pickCategory">
          <view class="picker">{{ categoryLabels[categoryIndex] }}</view>
        </picker>

        <view class="label">保护级别</view>
        <input v-model="form.protectionLevel" maxlength="80" placeholder="有明确来源才填写" />

        <view class="label">审核状态</view>
        <picker mode="selector" :range="reviewLabels" :value="reviewIndex" @change="pickReview">
          <view class="picker">{{ reviewLabels[reviewIndex] }}</view>
        </picker>

        <view class="label">生境</view>
        <textarea v-model="form.habitat" maxlength="20000" placeholder="生境描述" />

        <view class="label">形态特征</view>
        <textarea v-model="form.morphology" maxlength="20000" placeholder="形态特征" />

        <view class="label">简介</view>
        <textarea v-model="form.introduction" maxlength="20000" placeholder="物种简介" />

        <view class="label">资料来源</view>
        <textarea v-model="form.source" maxlength="20000" placeholder="来源、作者与许可" />

        <button class="action" :disabled="saving" @tap="save">{{ saving ? '保存中…' : '保存档案' }}</button>
      </view>
    </template>
  </view>
</template>

<style scoped>
.page{padding:28rpx}
.title{font-size:40rpx;font-weight:700;margin-bottom:24rpx}
.panel{padding:24rpx;background:white;border:1rpx solid #d4e1d7;border-radius:14rpx;margin:20rpx 0}
.label{font-size:26rpx;color:#5e7466;margin:18rpx 0 8rpx}
.picker,input,textarea{background:#f7faf7;border:1rpx solid #c6d6ca;border-radius:10rpx;padding:18rpx;font-size:27rpx;width:100%;box-sizing:border-box}
textarea{min-height:130rpx}
.action{margin-top:24rpx;font-size:28rpx}
.hint{font-size:25rpx;color:#617867;line-height:1.7;margin:10rpx 0}
.error{color:#8b3028;background:#f9e9e4;padding:16rpx;border-radius:8rpx;margin:12rpx 0}
</style>
