import { request } from '../request.js'

const taskPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}`

export function startExecution(taskId) {
  return request(`${taskPath(taskId)}/start`, { method: 'POST' })
}

export function getFlightRecords(taskId) {
  return request(`${taskPath(taskId)}/flights`)
}

export function createFlightRecord(taskId, data) {
  return request(`${taskPath(taskId)}/flights`, { method: 'POST', data, header: { 'content-type': 'application/json' } })
}

export function getExecutionProgress(taskId) {
  return request(`${taskPath(taskId)}/progress`)
}

export function recordPosition(taskId, data) {
  return request(`${taskPath(taskId)}/positions`, { method: 'POST', data, header: { 'content-type': 'application/json' } })
}

export function getFieldExceptions(taskId) {
  return request(`${taskPath(taskId)}/exceptions`)
}

export function applyFieldException(taskId, data) {
  return request(`${taskPath(taskId)}/exceptions`, { method: 'POST', data, header: { 'content-type': 'application/json' } })
}

export function reviewFieldException(taskId, exceptionId, data) {
  return request(`${taskPath(taskId)}/exceptions/${encodeURIComponent(exceptionId)}/review`, {
    method: 'POST', data, header: { 'content-type': 'application/json' }
  })
}
