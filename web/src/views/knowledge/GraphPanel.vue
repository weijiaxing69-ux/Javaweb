<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { knowledge } from '../../api/knowledge/index.js'
import { entityTypeLabels } from './utils.js'

// 知识关系图：后端返回 nodes/edges，前端用 SVG 做简单径向布局。
// 当前物种节点放中心，其他节点均匀分布在圆周上，不引入额外图表库。
const route = useRoute()
const graph = ref(null)
const loading = ref(true)
const error = ref('')
const selectedId = ref('')

// 计算每个节点的坐标：中心点 (380,250)，其他节点按角度分布在椭圆上。
const positions = computed(() => {
  const nodes = graph.value?.nodes || []
  if (!nodes.length) return {}
  const center = graph.value.entityId
  const others = nodes.filter(node => node.id !== center)
  const result = { [center]: { x: 380, y: 250 } }
  others.forEach((node, index) => {
    // 从正上方开始，顺时针平均分布。
    const angle = (Math.PI * 2 * index) / Math.max(others.length, 1) - Math.PI / 2
    result[node.id] = { x: 380 + Math.cos(angle) * 230, y: 250 + Math.sin(angle) * 180 }
  })
  return result
})

// 选中的节点用于下方详情卡；边只保留两端坐标都存在的，防止画到画布外。
const selected = computed(() => (graph.value?.nodes || []).find(node => node.id === selectedId.value) || null)
const edges = computed(() => (graph.value?.edges || []).filter(edge => positions.value[edge.subjectId] && positions.value[edge.objectId]))

// 节点名称超过 10 个字符就截断，避免文字超出圆点。
function label(name) {
  const text = String(name || '')
  return text.length > 10 ? text.slice(0, 10) + '…' : text
}

onMounted(async () => {
  loading.value = true
  try {
    // /species/{id}/graph 只返回已审核关系与当前用户可见节点。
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
    <div class="toolbar">
      <RouterLink :to="`/knowledge/species/${route.params.id}`">← 返回物种详情</RouterLink>
      <span class="hint">图中只展示已审核通过的知识关系与公开节点。</span>
    </div>
    <h2>知识关系图</h2>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" role="status">正在构建关系图…</p>

    <template v-else-if="graph">
      <p class="graph-caption">{{ graph.species.nameZh }} · {{ graph.species.scientificName }}</p>
      <div class="graph-wrap">
        <svg viewBox="0 0 760 500" role="img" :aria-label="`${graph.species.nameZh}的知识关系图`">
          <g v-for="edge in edges" :key="edge.id">
            <line
              :x1="positions[edge.subjectId].x"
              :y1="positions[edge.subjectId].y"
              :x2="positions[edge.objectId].x"
              :y2="positions[edge.objectId].y"
              class="edge"
            />
            <text
              :x="(positions[edge.subjectId].x + positions[edge.objectId].x) / 2"
              :y="(positions[edge.subjectId].y + positions[edge.objectId].y) / 2 - 6"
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
            @click="selectedId = node.id"
            @keydown.enter="selectedId = node.id"
          >
            <circle :cx="positions[node.id]?.x" :cy="positions[node.id]?.y" :r="node.id === graph.entityId ? 48 : 36" />
            <text :x="positions[node.id]?.x" :y="positions[node.id]?.y + 4" text-anchor="middle">{{ label(node.name) }}</text>
          </g>
        </svg>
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
