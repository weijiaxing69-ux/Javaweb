import { request } from '../request.js'

const planPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}/plan`
const versionsPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}/plan-versions`
const taskPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}`

export function getPlanContext(taskId) {
  return request(`${taskPath(taskId)}/context`)
}

export function getPlanDraft(taskId) {
  return request(planPath(taskId))
}

export function savePlanDraft(taskId, data) {
  return request(planPath(taskId), { method: 'PUT', data, header: { 'content-type': 'application/json' } })
}

export function publishPlan(taskId, lockVersion) {
  return request(`${planPath(taskId)}/publish`, {
    method: 'POST', data: { lockVersion }, header: { 'content-type': 'application/json' }
  })
}

export function getPlanVersions(taskId) {
  return request(versionsPath(taskId))
}

export function getPlanVersion(taskId, planId) {
  return request(`${versionsPath(taskId)}/${encodeURIComponent(planId)}`)
}
