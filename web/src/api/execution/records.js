import { request } from '../http.js'

// 通用记录接口由平台成员6的 ExecutionController 提供。
const recordsPath = '/api/execution/records'
// 后端 SELECT * 返回字段名可能按 mapper 配置变成驼峰；页面统一使用数据库的 snake_case。
function normalizeRecord(row) {
  if (!row || typeof row !== 'object' || Array.isArray(row)) return row
  return Object.fromEntries(Object.entries(row).map(([name, value]) => [
    name.replace(/[A-Z]/g, letter => `_${letter.toLowerCase()}`), value
  ]))
}

export async function listRecords(table) {
  const rows = await request(`${recordsPath}/${encodeURIComponent(table)}`)
  return Array.isArray(rows) ? rows.map(normalizeRecord) : []
}

export async function getRecord(table, id) {
  return normalizeRecord(await request(`${recordsPath}/${encodeURIComponent(table)}/${id}`))
}

export async function createRecord(table, data) {
  return normalizeRecord(await request(`${recordsPath}/${encodeURIComponent(table)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data)
  }))
}

export async function updateRecord(table, id, data) {
  return normalizeRecord(await request(`${recordsPath}/${encodeURIComponent(table)}/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data)
  }))
}

export function deleteRecord(table, id) {
  return request(`${recordsPath}/${encodeURIComponent(table)}/${id}`, { method: 'DELETE' })
}
