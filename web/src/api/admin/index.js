import { request } from '../http.js'

export function admin(path, options = {}) {
  return request('/api/admin' + path, options)
}

const query = params => {
  const search = new URLSearchParams()
  Object.entries(params || {}).forEach(([key, value]) => {
    if (value !== '' && value != null) search.set(key, String(value))
  })
  const text = search.toString()
  return text ? '?' + text : ''
}

export const getOverview = (params = {}) => admin('/overview' + query(params))
export const getOptions = () => admin('/options')
export const getLogs = (params = {}) => admin('/logs' + query(params))

/** 下载 CSV：带 Cookie 取回二进制，再由浏览器保存。 */
export async function downloadExport(type, params = {}) {
  const response = await fetch('/api/admin/export' + query({ type, ...params }), {
    credentials: 'same-origin'
  })
  if (!response.ok) throw new Error(`导出失败（${response.status}）`)
  const disposition = response.headers.get('content-disposition') || ''
  const match = disposition.match(/filename="?([^";]+)"?/)
  const fileName = match ? match[1] : `${type}.csv`
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
  return fileName
}
