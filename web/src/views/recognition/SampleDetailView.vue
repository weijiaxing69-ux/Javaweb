<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BackLink from '../../components/common/BackLink.vue'
import { deleteSample, getSample } from '../../api/recognition/samples.js'

const MEDIA = { IMAGE: '图片', AUDIO: '音频' }
const REVIEW = { PENDING: '待审核', APPROVED: '已通过', RETURNED: '已退回' }
const REVIEW_TAG = { PENDING: 'tag tag-warn', APPROVED: 'tag', RETURNED: 'tag tag-off' }
const VISIBILITY = { PRIVATE: '仅自己', ORG: '同单位', PUBLIC: '公开（审核后）' }

const route = useRoute()
const router = useRouter()
const sample = ref(null)
const error = ref('')
const imageFailed = ref(false)

function when(value) {
  return value ? value.slice(0, 16).replace('T', ' ') : '未填写'
}

async function load() {
  error.value = ''
  try {
    sample.value = await getSample(route.params.sampleId)
  } catch (cause) {
    error.value = cause.message
  }
}

async function remove() {
  if (!window.confirm('确认删除这个样本？')) return
  try {
    await deleteSample(route.params.sampleId)
    router.push('/recognition/samples')
  } catch (cause) {
    error.value = cause.message
  }
}

onMounted(load)
</script>

<template>
  <div class="wb-page">
    <BackLink to="/recognition/samples" label="返回样本列表" />

    <p v-if="error" class="error" role="alert">{{ error }}</p>

    <template v-if="sample">
      <header class="wb-page-head">
        <div>
          <p class="eyebrow">SAMPLE</p>
          <h1>样本 #{{ sample.sampleId }}</h1>
          <p class="wb-page-desc">
            {{ MEDIA[sample.mediaType] ?? sample.mediaType }}
            · <span :class="REVIEW_TAG[sample.reviewStatus] ?? 'tag'">{{ REVIEW[sample.reviewStatus] ?? sample.reviewStatus }}</span>
          </p>
        </div>
        <div class="export-actions">
          <RouterLink v-if="['PENDING', 'RETURNED'].includes(sample.reviewStatus)" class="wb-btn" :to="`/recognition/samples/${sample.sampleId}/edit`">编辑样本</RouterLink>
          <button class="link-btn danger" @click="remove">删除样本</button>
        </div>
      </header>

      <section class="panel sample-detail">
        <div class="sample-media">
          <img v-if="sample.mediaType === 'IMAGE' && !imageFailed" :src="sample.contentUrl" :alt="`样本 ${sample.sampleId} 预览`" @error="imageFailed = true">
          <div v-else-if="sample.mediaType === 'IMAGE'" class="media-missing">图片文件缺失，无法预览</div>
          <audio v-else :src="sample.contentUrl" controls preload="metadata">浏览器不支持音频播放。</audio>
        </div>

        <dl class="detail-list">
          <div>
            <dt>物种</dt>
            <dd>{{ sample.speciesName || '待鉴定' }}</dd>
          </div>
          <div>
            <dt>媒体类型</dt>
            <dd>{{ MEDIA[sample.mediaType] ?? sample.mediaType }}</dd>
          </div>
          <div>
            <dt>审核状态</dt>
            <dd><span :class="REVIEW_TAG[sample.reviewStatus] ?? 'tag'">{{ REVIEW[sample.reviewStatus] ?? sample.reviewStatus }}</span></dd>
          </div>
          <div>
            <dt>可见范围</dt>
            <dd>{{ VISIBILITY[sample.visibility] ?? sample.visibility }}</dd>
          </div>
          <div>
            <dt>采集时间</dt>
            <dd>{{ when(sample.collectedAt) }}</dd>
          </div>
          <div>
            <dt>创建时间</dt>
            <dd>{{ when(sample.createdAt) }}</dd>
          </div>
          <div class="wide">
            <dt>样本编号</dt>
            <dd>#{{ sample.sampleId }}（一份媒体内容只对应一个样本）</dd>
          </div>
        </dl>
      </section>
    </template>
  </div>
</template>
