import { request } from '../http.js'

const taskPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}`

export function startExecution(taskId) {
  return request(`${taskPath(taskId)}/start`, { method: 'POST' })
}

export function getFlightRecords(taskId) {
  return request(`${taskPath(taskId)}/flights`)
}

export function getTaskMedia(taskId) {
  return request(`${taskPath(taskId)}/media`)
}

export function uploadSiteMedia(taskId, siteId, files) {
  const body = new FormData()
  for (const file of files) body.append('files', file)
  return request(taskPath(taskId) + '/sites/' + encodeURIComponent(siteId) + '/media', {
    method: 'POST',
    body
  })
}

export function getFlightMedia(taskId, flightId) {
  return request(`${taskPath(taskId)}/flights/${encodeURIComponent(flightId)}/media`)
}

export function uploadFlightMedia(taskId, flightId, files) {
  const body = new FormData()
  for (const file of files) body.append('files', file)
  return request(`${taskPath(taskId)}/flights/${encodeURIComponent(flightId)}/media`, { method: 'POST', body })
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
