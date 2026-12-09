import { request } from '../http.js'

const tasksPath = '/api/execution/tasks'

export function listTasks(method) {
  const query = method ? `?method=${encodeURIComponent(method)}` : ''
  return request(`${tasksPath}${query}`)
}

export function createTask(payload) {
  return request(tasksPath, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  })
}

export function listTaskScopes() {
  return request(`${tasksPath}/scopes`)
}

export function listTargetSpecies() {
  return request(`${tasksPath}/species`)
}

export function listSubareas(workAreaId) {
  return request(`${tasksPath}/subareas?workAreaId=${encodeURIComponent(workAreaId)}`)
}

export function listAssignableAssignees(workAreaId) {
  return request(`${tasksPath}/assignees?workAreaId=${encodeURIComponent(workAreaId)}`)
}

export function listTaskAssignees(taskId) {
  return request(`${tasksPath}/${encodeURIComponent(taskId)}/assignees`)
}

export function respondToTask(taskId, payload) {
  return request(`${tasksPath}/${encodeURIComponent(taskId)}/response`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  })
}

export function reassignTask(taskId, payload) {
  return request(`${tasksPath}/${encodeURIComponent(taskId)}/reassign`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  })
}

// 导出接口返回文件，不走通用 JSON request；Session Cookie 和 CSRF 头仍按统一约定发送。
export async function downloadExecutionExport(taskIds, filters = {}) {
  const headers = new Headers({ 'Content-Type': 'application/json' })
  const csrfToken = localStorage.getItem('senzhi.csrfToken') || ''
  if (csrfToken) headers.set('X-CSRF-Token', csrfToken)
  const response = await fetch('/api/execution/exports/tasks.csv', {
    method: 'POST',
    headers,
    credentials: 'same-origin',
    body: JSON.stringify({
      taskIds,
      siteIds: filters.siteIds || [],
      speciesNames: filters.speciesNames || [],
      fromDate: filters.fromDate || null,
      toDate: filters.toDate || null
    })
  })
  if (!response.ok) {
    let body = null
    try { body = await response.json() } catch { /* 错误响应可能不是 JSON */ }
    throw new Error(body?.message || `导出失败（${response.status}）`)
  }
  const file = await response.blob()
  const url = URL.createObjectURL(file)
  const link = document.createElement('a')
  link.href = url
  link.download = '森知任务成果.csv'
  document.body.append(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}
