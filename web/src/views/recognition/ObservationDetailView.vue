<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BackLink from '../../components/common/BackLink.vue'
import { getSample } from '../../api/recognition/samples.js'
import { deleteObservation, getObservation, submitObservation } from '../../api/recognition/observations.js'

const STATUS = { DRAFT: '草稿', SUBMITTED: '已提交', RETURNED: '已退回', APPROVED: '已通过' }
const STATUS_TAG = { DRAFT: 'tag tag-plain', SUBMITTED: 'tag tag-warn', RETURNED: 'tag tag-off', APPROVED: 'tag' }
const VISIBILITY = { PRIVATE: '仅自己', ORG: '同单位', PUBLIC: '公开（审核后）' }
const LOCATION_SOURCE = { GPS: 'GPS 定位', SYSTEM: '系统定位', MAP: '地图选点', MANUAL: '手动输入', TEST: '测试模拟' }

const route = useRoute()
const router = useRouter()
const observation = ref(null)
const samples = ref([])
const brokenSamples = ref(new Set())
const error = ref('')
const busy = ref(false)

function markBroken(id) {
  brokenSamples.value.add(id)
}
const editable = () => ['DRAFT', 'RETURNED'].includes(observation.value?.status)

function when(value) {
  return value ? value.slice(0, 16).replace('T', ' ') : '—'
}

async function load() {
  error.value = ''
  try {
    observation.value = await getObservation(route.params.observationId)
    samples.value = await Promise.all(observation.value.sampleIds.map(getSample))
  } catch (cause) {
    error.value = cause.message
  }
}

async function submit() {
  if (!window.confirm('提交后普通编辑将被锁定，确认提交？')) return
  busy.value = true
  try {
    observation.value = await submitObservation(route.params.observationId)
  } catch (cause) {
    error.value = cause.message
  } finally {
    busy.value = false
  }
}

async function remove() {
  if (!window.confirm('确认删除这条观察草稿？')) return
  try {
    await deleteObservation(route.params.observationId)
    router.push('/recognition/observations')
  } catch (cause) {
    error.value = cause.message
  }
}

onMounted(load)
</script>

<template>
  <div class="wb-page">
    <BackLink to="/recognition/observations" label="返回观察列表" />

    <p v-if="error" class="error" role="alert">{{ error }}</p>

    <template v-if="observation">
      <header class="wb-page-head">
        <div>
          <p class="eyebrow">OBSERVATION</p>
          <h1>观察 #{{ observation.observationId }}</h1>
          <p class="wb-page-desc">
            {{ observation.speciesName || observation.provisionalName || '待鉴定' }}
            · {{ when(observation.observedAt) }}
            · <span :class="STATUS_TAG[observation.status] ?? 'tag'">{{ STATUS[observation.status] ?? observation.status }}</span>
          </p>
        </div>
        <div v-if="editable()" class="export-actions">
          <RouterLink class="wb-btn" :to="`/recognition/observations/${observation.observationId}/edit`">编辑</RouterLink>
          <button class="wb-btn" :disabled="busy" @click="submit">{{ busy ? '提交中…' : '提交观察' }}</button>
          <button class="link-btn danger" @click="remove">删除草稿</button>
        </div>
      </header>

      <section class="panel">
        <div class="panel-head"><h2>观察信息</h2><span>提交后内容锁定，等待审核</span></div>
        <dl class="detail-list">
          <div>
            <dt>物种</dt>
            <dd>{{ observation.speciesName || '待鉴定' }}</dd>
          </div>
          <div>
            <dt>暂定名称</dt>
            <dd>{{ observation.provisionalName || '未填写' }}</dd>
          </div>
          <div>
            <dt>观察时间</dt>
            <dd>{{ when(observation.observedAt) }}</dd>
          </div>
          <div>
            <dt>生境</dt>
            <dd>{{ observation.habitat }}</dd>
          </div>
          <div>
            <dt>数量</dt>
            <dd>{{ observation.quantity ?? '未填写' }}</dd>
          </div>
          <div>
            <dt>可见范围</dt>
            <dd>{{ VISIBILITY[observation.visibility] ?? observation.visibility }}</dd>
          </div>
          <div>
            <dt>位置来源</dt>
            <dd>{{ LOCATION_SOURCE[observation.locationSource] ?? observation.locationSource }}</dd>
          </div>
          <div>
            <dt>经纬度（WGS84）</dt>
            <dd>{{ observation.longitude != null ? `${observation.longitude}, ${observation.latitude}` : '未记录' }}</dd>
          </div>
          <div>
            <dt>公开行政区</dt>
            <dd>{{ observation.publicRegion || '未填写' }}</dd>
          </div>
          <div>
            <dt>状态</dt>
            <dd><span :class="STATUS_TAG[observation.status] ?? 'tag'">{{ STATUS[observation.status] ?? observation.status }}</span></dd>
          </div>
          <div class="wide">
            <dt>观察说明</dt>
            <dd>{{ observation.description || '未填写' }}</dd>
          </div>
        </dl>
      </section>

      <section class="panel">
        <div class="panel-head"><h2>关联样本（{{ samples.length }}）</h2></div>
        <p v-if="!samples.length" class="panel-empty">未关联样本。可以编辑观察记录后关联图片或音频。</p>
        <div v-else class="obs-samples">
          <RouterLink v-for="sample in samples" :key="sample.sampleId" class="obs-sample" :to="`/recognition/samples/${sample.sampleId}`">
            <img v-if="sample.mediaType === 'IMAGE' && !brokenSamples.has(sample.sampleId)" :src="sample.contentUrl" :alt="`样本 ${sample.sampleId}`" @error="markBroken(sample.sampleId)">
            <div v-else-if="sample.mediaType === 'IMAGE'" class="media-missing media-missing-sm">图片缺失</div>
            <audio v-else :src="sample.contentUrl" controls preload="none"></audio>
            <strong>样本 #{{ sample.sampleId }}</strong>
            <span>{{ sample.speciesName || '待鉴定' }} · {{ sample.mediaType === 'AUDIO' ? '音频' : '图片' }}</span>
          </RouterLink>
        </div>
      </section>
    </template>
  </div>
</template>
