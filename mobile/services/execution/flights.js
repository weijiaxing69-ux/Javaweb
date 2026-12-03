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
