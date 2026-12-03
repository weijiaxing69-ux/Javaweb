export const rankLabels = {
  KINGDOM: '界',
  PHYLUM: '门',
  CLASS: '纲',
  ORDER: '目',
  FAMILY: '科',
  GENUS: '属',
  SPECIES: '种',
  OTHER: '其他'
}

export const categoryLabels = { ANIMAL: '动物', PLANT: '植物' }
export const reviewLabels = { PENDING: '待审核', APPROVED: '已通过', RETURNED: '已退回' }
export const articleStatusLabels = {
  DRAFT: '草稿',
  PENDING: '待审核',
  PUBLISHED: '已发布',
  RETURNED: '已退回',
  OFFLINE: '已下线'
}
export const entityTypeLabels = {
  SPECIES: '物种',
  OBSERVATION: '观察',
  ARTICLE: '文章',
  HABITAT: '生境',
  FOOD: '食物',
  OTHER: '其他'
}

export function flattenTaxa(nodes, depth = 0, rows = []) {
  for (const node of nodes || []) {
    rows.push({ ...node, depth })
    flattenTaxa(node.children, depth + 1, rows)
  }
  return rows
}

export function dateText(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

export function statusClass(value) {
  return `status-${String(value || '').toLowerCase()}`
}

export function pageCount(total, pageSize) {
  return Math.max(1, Math.ceil((total || 0) / (pageSize || 20)))
}
