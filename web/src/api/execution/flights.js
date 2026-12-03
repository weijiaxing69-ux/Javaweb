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
