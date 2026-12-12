<script setup>
import { computed, inject, onMounted, reactive, ref, watch } from 'vue'
import { knowledge, write } from '../../api/knowledge/index.js'
import { dateText, flattenTaxa, rankLabels } from './utils.js'

// 分类树页面：左侧展示树，右侧展示选中节点详情，管理员可以新建/编辑/删除。
const canAdmin = inject('knowledgeCanAdmin')
const tree = ref([])
// 树在前端展平成一维数组，用 paddingLeft 表达层级，便于键盘和点击操作。
const flat = computed(() => flattenTaxa(tree.value))
// 折叠状态：默认全部展开，仅记录被用户收起的节点。
const collapsed = ref(new Set())
const visible = computed(() => {
  const rows = []
  const walk = (nodes, depth) => {
    for (const node of nodes || []) {
      const hasChildren = Array.isArray(node.children) && node.children.length > 0
      rows.push({ ...node, depth, hasChildren })
      if (hasChildren && !collapsed.value.has(node.id)) walk(node.children, depth + 1)
    }
  }
  walk(tree.value, 0)
  return rows
})
function toggleNode(node) {
  const next = new Set(collapsed.value)
  if (next.has(node.id)) next.delete(node.id)
  else next.add(node.id)
  collapsed.value = next
}
function expandAll() {
  collapsed.value = new Set()
}
const selectedId = ref('')
const detail = ref(null)
const selected = computed(() => detail.value || flat.value.find(item => item.id === selectedId.value) || null)
const loading = ref(true)
const saving = ref(false)
const formOpen = ref(false)
const error = ref('')
const notice = ref('')
const editingId = ref(null)
const form = reactive({
  parentId: '',
  nameZh: '',
  scientificName: '',
  rankCode: 'FAMILY',
  source: '',
  sortNo: 0
})

const ranks = Object.entries(rankLabels)
// 编辑节点时，父分类不能选择自己或自己的后代，否则会形成环。
const parentChoices = computed(() => {
  const blocked = new Set()
  if (editingId.value) {
    const collect = node => {
      blocked.add(node.id)
      for (const child of node.children || []) collect(child)
    }
    const current = flat.value.find(item => item.id === editingId.value)
    if (current) collect(current)
  }
  return flat.value.filter(item => !blocked.has(item.id))
})

// 读取整棵树；keepSelection=false 用于删除后重置选中项。
async function load(keepSelection = true) {
  loading.value = true
  error.value = ''
  try {
    tree.value = await knowledge('/taxa/tree')
    if (!keepSelection || !flat.value.some(item => item.id === selectedId.value)) {
      selectedId.value = flat.value[0]?.id || ''
    }
  } catch (ex) {
    error.value = ex.message
  } finally {
    loading.value = false
  }
}

// 清空表单并关闭编辑框；parentId 用于“在某节点下加下级”。
function reset(parentId = '') {
  formOpen.value = false
  editingId.value = null
  Object.assign(form, {
    parentId,
    nameZh: '',
    scientificName: '',
    rankCode: 'FAMILY',
    source: '',
    sortNo: 0
  })
}

function startCreate(parentId = '') {
  notice.value = ''
  reset(parentId)
  formOpen.value = true
}

// 点击编辑时，把当前节点的值拷贝到表单（不直接绑定原对象，避免未保存就修改列表）。
function startEdit() {
  if (!selected.value) return
  notice.value = ''
  editingId.value = selected.value.id
  Object.assign(form, {
    parentId: selected.value.parentId || '',
    nameZh: selected.value.nameZh,
    scientificName: selected.value.scientificName,
    rankCode: selected.value.rankCode,
    source: selected.value.source,
    sortNo: selected.value.sortNo ?? 0
  })
  formOpen.value = true
}

// 树节点只包含概要，选中后再请求详情补充 path、childCount 等字段。
async function loadDetail(id) {
  if (!id) {
    detail.value = null
    return
  }
  try {
    detail.value = await knowledge(`/taxa/${id}`)
  } catch (ex) {
    error.value = ex.message
  }
}

// 新建用 POST /taxa，编辑用 PATCH /taxa/{id}；保存后重新加载树和详情。
async function save() {
  saving.value = true
  error.value = ''
  notice.value = ''
  try {
    const body = {
      parentId: form.parentId || null,
      nameZh: form.nameZh,
      scientificName: form.scientificName,
      rankCode: form.rankCode,
      source: form.source,
      sortNo: Number(form.sortNo) || 0
    }
    const result = editingId.value
      ? await write(`/taxa/${editingId.value}`, 'PATCH', body)
      : await write('/taxa', 'POST', body)
    selectedId.value = result.id
    notice.value = editingId.value ? '分类已更新' : '分类已创建'
    reset()
    await load()
    await loadDetail(result.id)
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

// 删除前二次确认；后端会拒绝删除仍有下级分类或物种的节点。
async function remove() {
  if (!selected.value) return
  if (!confirm(`确认删除分类“${selected.value.nameZh}”？存在下级分类或物种时会被拒绝。`)) return
  saving.value = true
  error.value = ''
  try {
    await write(`/taxa/${selected.value.id}`, 'DELETE')
    notice.value = '分类已删除'
    selectedId.value = ''
    await load(false)
  } catch (ex) {
    error.value = ex.message
  } finally {
    saving.value = false
  }
}

onMounted(load)
// 选中项变化时加载详情；immediate 未开启，首次由 load 设置 selectedId 触发。
watch(selectedId, id => loadDetail(id))
</script>

<template>
  <div class="kn-panel">
    <div class="panel-heading">
      <div>
        <h2>分类树</h2>
        <p class="hint">分类节点是物种档案的挂载位置。物种必须关联“种”级节点。</p>
      </div>
      <button v-if="canAdmin" class="secondary" @click="startCreate('')">新建根分类</button>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" role="status">正在读取分类树…</p>

    <div v-else class="split">
      <div class="tree-box">
        <div class="tree-toolbar">
          <span>共 {{ flat.length }} 个节点</span>
          <button v-if="collapsed.size" type="button" class="tree-expand-all" @click="expandAll">全部展开</button>
        </div>
        <p v-if="!flat.length" class="empty">暂无分类节点</p>
        <div
          v-for="node in visible"
          :key="node.id"
          class="tree-row"
          :class="{ active: node.id === selectedId, 'has-children': node.hasChildren }"
          :style="{ paddingLeft: 8 + node.depth * 20 + 'px' }"
          role="button"
          tabindex="0"
          @click="selectedId = node.id"
          @keydown.enter.prevent="selectedId = node.id"
          @keydown.space.prevent="selectedId = node.id"
        >
          <button
            v-if="node.hasChildren"
            type="button"
            class="tree-toggle"
            :aria-expanded="!collapsed.has(node.id)"
            :aria-label="collapsed.has(node.id) ? '展开下级' : '收起下级'"
            @click.stop="toggleNode(node)"
          >{{ collapsed.has(node.id) ? '▸' : '▾' }}</button>
          <span v-else class="tree-spacer" aria-hidden="true" />
          <span class="rank">{{ rankLabels[node.rankCode] || node.rankCode }}</span>
          <span class="tree-name">{{ node.nameZh }}</span>
          <span class="tree-count">{{ node.speciesCount }} 种</span>
        </div>
      </div>

      <div v-if="selected" class="detail-box">
        <div class="detail-title">
          <div>
            <h3>{{ selected.nameZh }}</h3>
            <em>{{ selected.scientificName }}</em>
          </div>
          <div class="actions">
            <button v-if="canAdmin" class="secondary" @click="startEdit">编辑</button>
            <button v-if="canAdmin" class="secondary" @click="startCreate(selected.id)">加下级</button>
            <button v-if="canAdmin" class="danger" :disabled="saving" @click="remove">删除</button>
          </div>
        </div>
        <dl class="details">
          <dt>等级</dt><dd>{{ rankLabels[selected.rankCode] || selected.rankCode }}</dd>
          <dt>分类路径</dt>
          <dd>
            <span v-if="!selected.path?.length">根节点</span>
            <span v-else>{{ selected.path.map(item => item.nameZh).join(' / ') }}</span>
          </dd>
          <dt>直接下级</dt><dd>{{ selected.childCount }} 个</dd>
          <dt>直接挂载物种</dt><dd>{{ selected.speciesCount }} 个</dd>
          <dt>排序号</dt><dd>{{ selected.sortNo }}</dd>
          <dt>来源</dt><dd class="pre">{{ selected.source }}</dd>
          <dt>更新时间</dt><dd>{{ dateText(selected.updatedAt) }}</dd>
        </dl>
        <RouterLink v-if="selected.rankCode === 'SPECIES'" class="button" :to="{ path: '/knowledge/species', query: { taxonId: selected.id } }">查看该分类下物种</RouterLink>
        <p v-else class="hint">物种档案直接挂载在“种”级分类节点下，请选择种级节点查看关联物种。</p>
      </div>
      <p v-else class="empty">请选择左侧分类节点查看详情。</p>
    </div>

    <form v-if="canAdmin && formOpen" class="resource-form" @submit.prevent="save">
      <h3>{{ editingId ? '编辑分类' : '新建分类' }}</h3>
      <label>父分类
        <select v-model="form.parentId">
          <option value="">根节点</option>
          <option v-for="item in parentChoices" :key="item.id" :value="item.id">{{ '　'.repeat(item.depth) }}{{ item.nameZh }}（{{ rankLabels[item.rankCode] }}）</option>
        </select>
      </label>
      <label>分类等级
        <select v-model="form.rankCode" required>
          <option v-for="[value, label] of ranks" :key="value" :value="value">{{ label }}（{{ value }}）</option>
        </select>
      </label>
      <label>中文名<input v-model="form.nameZh" required maxlength="100" /></label>
      <label>学名<input v-model="form.scientificName" required maxlength="180" /></label>
      <label>排序号<input v-model="form.sortNo" type="number" min="0" step="1" /></label>
      <label class="wide">来源<textarea v-model="form.source" required rows="3" maxlength="20000" /></label>
      <div class="toolbar wide">
        <button :disabled="saving">{{ saving ? '保存中…' : '保存分类' }}</button>
        <button type="button" class="secondary" @click="reset()">取消</button>
      </div>
    </form>
  </div>
</template>
