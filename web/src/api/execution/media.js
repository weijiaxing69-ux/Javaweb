import { request } from '../http.js'

// 现场观察和媒体接口由平台已有的 ExecutionController 提供。
const taskPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}`

function normalize(row) {
  if (!row || typeof row !== 'object' || Array.isArray(row)) return row
  return Object.fromEntries(Object.entries(row).map(([key, value]) => [
    key.replace(/[A-Z]/g, letter => `_${letter.toLowerCase()}`), value
  ]))
}

export async function listObservations(taskId, executionId) {
  const rows = await request(`${taskPath(taskId)}/executions/${encodeURIComponent(executionId)}/observations`)
  return Array.isArray(rows) ? rows.map(row => ({ ...normalize(row), media: (row.media || []).map(normalize) })) : []
}

export async function saveObservation(taskId, executionId, siteId, data, observationId = '') {
  const base = `${taskPath(taskId)}/executions/${encodeURIComponent(executionId)}/sites/${encodeURIComponent(siteId)}/observations`
  const path = observationId ? `${base}/${encodeURIComponent(observationId)}` : base
  const result = await request(path, {
    method: observationId ? 'PUT' : 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data)
  })
  return { ...normalize(result), media: (result.media || []).map(normalize) }
}

export function uploadObservationMedia(taskId, observationId, files, onProgress) {
  return uploadFiles(`${taskPath(taskId)}/observations/${encodeURIComponent(observationId)}/media`, files, onProgress)
}

export async function listFlightMedia(taskId, flightId) {
  const rows = await request(`${taskPath(taskId)}/flights/${encodeURIComponent(flightId)}/media`)
  return Array.isArray(rows) ? rows.map(normalize) : []
}

export function uploadFlightMedia(taskId, flightId, files, onProgress) {
  return uploadFiles(`${taskPath(taskId)}/flights/${encodeURIComponent(flightId)}/media`, files, onProgress)
}

// 用 XHR 显示进度条，浏览器会自动带 Session Cookie，同时附上项目约定的 CSRF Token。
function uploadFiles(path, files, onProgress) {
  const form = new FormData()
  for (const file of files) form.append('files', file)

  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    xhr.open('POST', path)
    xhr.withCredentials = true
    const token = localStorage.getItem('senzhi.csrfToken') || ''
    if (token) xhr.setRequestHeader('X-CSRF-Token', token)
    xhr.upload.onprogress = event => {
      if (event.lengthComputable && onProgress) onProgress(Math.round(event.loaded * 100 / event.total))
    }
    xhr.onerror = () => reject(new Error('上传失败，请检查网络后重试。'))
    xhr.onload = () => {
      let body = null
      try { body = JSON.parse(xhr.responseText) } catch { /* 返回内容不是 JSON 时会显示通用错误 */ }
      if (xhr.status < 200 || xhr.status >= 300 || body?.code !== 'OK') {
        reject(new Error(body?.message || body?.detail || `上传失败（${xhr.status}）`))
        return
      }
      if (body.data?.csrfToken) localStorage.setItem('senzhi.csrfToken', body.data.csrfToken)
      resolve(Array.isArray(body.data) ? body.data.map(normalize) : body.data)
    }
    xhr.send(form)
  })
}
