// 后端返回的英文枚举值在这里统一映射成中文，避免每个页面各写一份。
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

/**
 * 把分类树递归展平成一维数组，并记录每行 depth。
 * 下拉框不能直接渲染树，展平后用缩进表达层级。
 */
export function flattenTaxa(nodes, depth = 0, rows = []) {
  for (const node of nodes || []) {
    rows.push({ ...node, depth })
    flattenTaxa(node.children, depth + 1, rows)
  }
  return rows
}

/** 把后端 ISO 时间截成“yyyy-MM-dd HH:mm”，空值显示破折号。 */
export function dateText(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

/** 把状态枚举转成 CSS 类名，例如 APPROVED -> status-approved。 */
export function statusClass(value) {
  return `status-${String(value || '').toLowerCase()}`
}

/** 计算总页数，至少为 1 页，避免空列表时分页器显示 0。 */
export function pageCount(total, pageSize) {
  return Math.max(1, Math.ceil((total || 0) / (pageSize || 20)))
}
