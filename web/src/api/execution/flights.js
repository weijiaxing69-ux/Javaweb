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
