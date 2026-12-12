<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { knowledge } from '../../api/knowledge/index.js'
import { entityTypeLabels } from './utils.js'
import BackLink from '../../components/common/BackLink.vue'

// 知识关系图：后端返回 nodes/edges，前端用 SVG 做径向布局。
// 支持拖动画布、滚轮缩放、拖动单个节点，避免节点过多时看不清。
const route = useRoute()
const graph = ref(null)
const loading = ref(true)
const error = ref('')
const selectedId = ref('')

const svgEl = ref(null)
const view = reactive({ x: 0, y: 0, scale: 1 })
const overrides = reactive({})
let drag = null
const MIN_SCALE = 0.5
const MAX_SCALE = 2.5

const BASE = { cx: 380, cy: 250, rx: 230, ry: 180 }

const positions = computed(() => {
  const nodes = graph.value?.nodes || []
  if (!nodes.length) return {}
  const center = graph.value.entityId
  const others = nodes.filter(node => node.id !== center)
  const result = { [center]: { x: BASE.cx, y: BASE.cy } }
  others.forEach((node, index) => {
    const angle = (Math.PI * 2 * index) / Math.max(others.length, 1) - Math.PI / 2
    result[node.id] = { x: BASE.cx + Math.cos(angle) * BASE.rx, y: BASE.cy + Math.sin(angle) * BASE.ry }
  })
  return result
})

/** 拖动过的节点使用手动位置，其余沿用径向布局。 */
function pos(id) {
  return overrides[id] ?? positions.value[id] ?? { x: 0, y: 0 }
}

const selected = computed(() => (graph.value?.nodes || []).find(node => node.id === selectedId.value) || null)
const edges = computed(() => (graph.value?.edges || []).filter(edge => positions.value[edge.subjectId] && positions.value[edge.objectId]))
const transform = computed(() => `translate(${view.x} ${view.y}) scale(${view.scale})`)

function label(name) {
  const text = String(name || '')
  return text.length > 10 ? text.slice(0, 10) + '…' : text
}

function clamp(value, min, max) {
  return Math.min(max, Math.max(min, value))
}

/** 屏幕坐标转 SVG 画布坐标（未含视图变换）。 */
function toCanvas(event) {
  const svg = svgEl.value
  if (!svg) return { x: 0, y: 0 }
  const point = svg.createSVGPoint()
  point.x = event.clientX
  point.y = event.clientY
  const local = point.matrixTransform(svg.getScreenCTM().inverse())
  return { x: local.x, y: local.y }
}

/** 屏幕坐标转“节点坐标系”，已扣掉平移和缩放。 */
function toNodeSpace(event) {
  const point = toCanvas(event)
  return { x: (point.x - view.x) / view.scale, y: (point.y - view.y) / view.scale }
}

function startPan(event) {
  if (event.target.closest?.('.node')) return
  drag = { type: 'pan', start: toCanvas(event), ox: view.x, oy: view.y }
  event.currentTarget.setPointerCapture?.(event.pointerId)
}

function startNodeDrag(event, node) {
  drag = { type: 'node', id: node.id }
  event.currentTarget.setPointerCapture?.(event.pointerId)
}

function onMove(event) {
  if (!drag) return
  if (drag.type === 'pan') {
    const point = toCanvas(event)
    view.x = drag.ox + (point.x - drag.start.x)
    view.y = drag.oy + (point.y - drag.start.y)
  } else {
    overrides[drag.id] = toNodeSpace(event)
  }
}

function endDrag() {
  drag = null
}

function zoomBy(factor) {
  const next = clamp(view.scale * factor, MIN_SCALE, MAX_SCALE)
  // 以画布中心为锚点缩放，避免内容跑出视野。
  const cx = 380, cy = 250
  view.x = cx - (cx - view.x) * (next / view.scale)
  view.y = cy - (cy - view.y) * (next / view.scale)
  view.scale = next
}

function onWheel(event) {
  zoomBy(event.deltaY < 0 ? 1.1 : 1 / 1.1)
}

function resetView() {
  view.x = 0
  view.y = 0
  view.scale = 1
  Object.keys(overrides).forEach(key => delete overrides[key])
}

onMounted(async () => {
  loading.value = true
  try {
    graph.value = await knowledge(`/species/${route.params.id}/graph`)
    selectedId.value = graph.value.entityId
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="kn-panel">
    <BackLink :to="`/knowledge/species/${route.params.id}`" label="返回物种详情" />

    <div class="panel-heading">
      <div>
        <h2>知识关系图</h2>
        <p class="hint">图中只展示已审核通过的知识关系与公开节点。可拖动画布、滚轮缩放、直接拖动节点。</p>
      </div>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" role="status">正在构建关系图…</p>

    <template v-else-if="graph">
      <div class="graph-toolbar">
        <button type="button" class="link-btn" @click="zoomBy(1.2)">放大</button>
        <button type="button" class="link-btn" @click="zoomBy(1 / 1.2)">缩小</button>
        <button type="button" class="link-btn" @click="resetView">重置视图</button>
        <span class="graph-caption">{{ graph.species.nameZh }} · {{ graph.species.scientificName }}</span>
      </div>

      <div class="graph-wrap">
        <div class="graph-canvas">
          <svg
            ref="svgEl"
            viewBox="0 0 760 500"
            role="img"
            :aria-label="`${graph.species.nameZh}的知识关系图`"
            @pointerdown="startPan"
            @pointermove="onMove"
            @pointerup="endDrag"
            @pointercancel="endDrag"
            @pointerleave="endDrag"
            @wheel.prevent="onWheel"
          >
            <g :transform="transform">
              <g v-for="edge in edges" :key="edge.id">
                <line
                  :x1="pos(edge.subjectId).x"
                  :y1="pos(edge.subjectId).y"
                  :x2="pos(edge.objectId).x"
                  :y2="pos(edge.objectId).y"
                  class="edge"
                />
                <text
                  :x="(pos(edge.subjectId).x + pos(edge.objectId).x) / 2"
                  :y="(pos(edge.subjectId).y + pos(edge.objectId).y) / 2 - 6"
                  class="edge-label"
                >{{ edge.predicate }}</text>
              </g>

              <g
                v-for="node in graph.nodes"
                :key="node.id"
                class="node"
                :class="['node-' + String(node.entityType).toLowerCase(), { selected: node.id === selectedId }]"
                role="button"
                tabindex="0"
                @pointerdown.stop="startNodeDrag($event, node)"
                @click="selectedId = node.id"
                @keydown.enter="selectedId = node.id"
              >
                <circle :cx="pos(node.id).x" :cy="pos(node.id).y" :r="node.id === graph.entityId ? 44 : 32" />
                <text :x="pos(node.id).x" :y="pos(node.id).y + 4" text-anchor="middle">{{ label(node.name) }}</text>
              </g>
            </g>
          </svg>
        </div>
      </div>

      <div v-if="selected" class="graph-detail">
        <h3>{{ selected.name }}</h3>
        <p><span class="badge">{{ entityTypeLabels[selected.entityType] || selected.entityType }}</span></p>
        <p class="pre">{{ selected.description || '暂无简介' }}</p>
        <p class="hint">来源：{{ selected.source }}</p>
      </div>
      <p v-if="!graph.edges?.length" class="empty">该物种还没有已审核的知识关系。</p>
    </template>
  </div>
</template>
