import { request } from '../http.js'

const taskPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}`

export function startExecution(taskId) {
  return request(`${taskPath(taskId)}/start`, { method: 'POST' })
}

export function getFlightRecords(taskId) {
  return request(`${taskPath(taskId)}/flights`)
}

export function createFlightRecord(taskId, payload) {
  return request(`${taskPath(taskId)}/flights`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  })
}

export function getExecutionProgress(taskId) {
  return request(`${taskPath(taskId)}/progress`)
}

export function recordPosition(taskId, payload) {
  return request(`${taskPath(taskId)}/positions`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
  })
}

export function getFieldExceptions(taskId) {
  return request(`${taskPath(taskId)}/exceptions`)
}

export function applyFieldException(taskId, payload) {
  return request(`${taskPath(taskId)}/exceptions`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
  })
}

export function reviewFieldException(taskId, exceptionId, payload) {
  return request(`${taskPath(taskId)}/exceptions/${encodeURIComponent(exceptionId)}/review`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
  })
}

export function getTaskSubmissions(taskId) {
  return request(`${taskPath(taskId)}/submissions`)
}

export function createTaskSubmission(taskId, payload) {
  return request(`${taskPath(taskId)}/submissions`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
  })
}

export function reviewTaskSubmission(taskId, submissionId, payload) {
  return request(`${taskPath(taskId)}/submissions/${encodeURIComponent(submissionId)}/acceptance`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
  })
}

export function getTaskObservations(taskId) {
  return request(`${taskPath(taskId)}/observations`)
}

export function saveTaskObservation(taskId, payload, observationId = '') {
  const path = `${taskPath(taskId)}/observations${observationId ? `/${encodeURIComponent(observationId)}` : ''}`
  return request(path, {
    method: observationId ? 'PUT' : 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  })
}

export function uploadObservationMedia(taskId, observationId, files, onProgress) {
  return uploadFiles(`${taskPath(taskId)}/observations/${encodeURIComponent(observationId)}/media`, files, onProgress)
}

export function getFlightMedia(taskId, flightId) {
  return request(`${taskPath(taskId)}/flights/${encodeURIComponent(flightId)}/media`)
}

export function uploadFlightMedia(taskId, flightId, files, onProgress) {
  return uploadFiles(`${taskPath(taskId)}/flights/${encodeURIComponent(flightId)}/media`, files, onProgress)
}

// XHR 用来显示上传进度；Cookie 仍由浏览器自动发送，CSRF 头和普通请求保持相同。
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
    xhr.onerror = () => reject(new Error('文件上传失败，请检查网络后重试。'))
    xhr.onload = () => {
      let body = null
      try { body = JSON.parse(xhr.responseText) } catch { /* 服务器没有返回JSON */ }
      if (xhr.status < 200 || xhr.status >= 300 || body?.code !== 'OK') {
        reject(new Error(body?.message || `上传失败（${xhr.status}）`))
        return
      }
      if (body.data?.csrfToken) localStorage.setItem('senzhi.csrfToken', body.data.csrfToken)
      resolve(body.data)
    }
    xhr.send(form)
  })
}
