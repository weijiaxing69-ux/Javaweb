<script setup>
import { computed, inject, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { knowledge, write } from '../../api/knowledge/index.js'
import { categoryLabels, dateText, reviewLabels } from './utils.js'

// 物种详情页：展示档案、收藏开关、审核操作和知识关系图入口。
const route = useRoute()
const router = useRouter()
const session = inject('knowledgeSession')
const canReview = inject('knowledgeCanReview')
const species = ref(null)
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')

// canEdit 由后端根据“专家/管理员/本人维护”计算，前端不重复实现权限规则。
const canEdit = computed(() => Boolean(species.value?.canEdit))
const counts = computed(() => species.value?.sampleCounts || {})

async function load() {
  loading.value = true
  error.value = ''
  try {
    species.value = await knowledge(`/species/${route.params.id}`)
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// 收藏是幂等开关：已收藏调用 DELETE，未收藏调用 PUT。
// 返回新对象而不是原地修改，保持 Vue 的不可变更新习惯。
async function toggleFavorite() {
  saving.value = true
  error.value = ''
  try {
    const result = species.value.favorited
      ? await write(`/favorites/${species.value.id}`, 'DELETE')
      : await write(`/favorites/${species.value.id}`, 'PUT')
    species.value = { ...species.value, favorited: result.active }
    notice.value = result.active ? '已加入收藏' : '已取消收藏'
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 审核操作复用 PATCH /species/{id}，只提交 reviewStatus 一个字段。
async function review(status) {
  if (!confirm(`确认将该物种档案标记为“${reviewLabels[status]}”？`)) return
  saving.value = true
  error.value = ''
  try {
    species.value = await write(`/species/${species.value.id}`, 'PATCH', { reviewStatus: status })
    notice.value = `审核状态已更新为“${reviewLabels[status]}”`
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 逻辑删除：后台保留历史，前端删除后回到列表页。
async function remove() {
  if (!confirm(`确认删除物种档案“${species.value.nameZh}”？删除后历史仍保留。`)) return
  saving.value = true
  error.value = ''
  try {
    await write(`/species/${species.value.id}`, 'DELETE')
    router.push('/knowledge/species')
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
      <RouterLink to="/knowledge/species">← 返回物种图鉴</RouterLink>
      <template v-if="species">
        <RouterLink v-if="canEdit" class="button" :to="`/knowledge/species/${species.id}/edit`">编辑档案</RouterLink>
        <RouterLink class="button secondary" :to="`/knowledge/species/${species.id}/graph`">知识关系图</RouterLink>
        <button class="secondary" :disabled="saving" @click="toggleFavorite">{{ species.favorited ? '取消收藏' : '收藏物种' }}</button>
        <button v-if="canReview && species.reviewStatus !== 'APPROVED'" class="secondary" :disabled="saving" @click="review('APPROVED')">通过审核</button>
        <button v-if="canReview && species.reviewStatus !== 'RETURNED'" class="secondary" :disabled="saving" @click="review('RETURNED')">退回修改</button>
        <button v-if="canEdit" class="danger" :disabled="saving" @click="remove">删除</button>
      </template>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" role="status">正在读取物种档案…</p>

    <template v-else-if="species">
      <figure v-if="species.imageUrl" class="species-cover">
        <img :src="species.imageUrl" :alt="`${species.nameZh}（${species.scientificName}）`" />
        <figcaption>图片来源：Wikimedia Commons / iNaturalist；作者与许可见项目内 species-images/sources.json</figcaption>
      </figure>
      <section class="species-hero">
        <div>
          <div class="card-top">
            <span class="tag">{{ categoryLabels[species.category] || species.category }}</span>
            <span class="badge" :class="'status-' + String(species.reviewStatus).toLowerCase()">{{ reviewLabels[species.reviewStatus] || species.reviewStatus }}</span>
          </div>
          <h2>{{ species.nameZh }}</h2>
          <em class="scientific">{{ species.scientificName }}</em>
        </div>
        <div class="count-grid">
          <div><strong>{{ counts.imageCount ?? 0 }}</strong><span>样本图片</span></div>
          <div><strong>{{ counts.audioCount ?? 0 }}</strong><span>音频样本</span></div>
          <div><strong>{{ counts.sampleCount ?? 0 }}</strong><span>样本记录</span></div>
        </div>
      </section>

      <dl class="details">
        <dt>分类路径</dt>
        <dd>
          <span v-if="species.taxonPath?.length">{{ species.taxonPath.map(item => item.nameZh).join(' / ') }}</span>
          <span v-else>—</span>
        </dd>
        <dt>保护级别</dt><dd>{{ species.protectionLevel || '未标注' }}</dd>
        <dt>生境</dt><dd class="pre">{{ species.habitat }}</dd>
        <dt>形态特征</dt><dd class="pre">{{ species.morphology }}</dd>
        <dt>简介</dt><dd class="pre">{{ species.introduction }}</dd>
        <dt>资料来源</dt><dd class="pre">{{ species.source }}</dd>
        <dt>维护人编号</dt><dd>{{ species.maintainerId }}</dd>
        <dt>更新时间</dt><dd>{{ dateText(species.updatedAt) }}</dd>
      </dl>
    </template>
    <p v-else class="empty">物种档案不存在或尚未公开。</p>
  </div>
</template>
