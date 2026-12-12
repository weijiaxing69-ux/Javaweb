import { request } from '../http.js'

const planPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}/plan`
const versionsPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}/plan-versions`
const taskPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}`

export function getPlanContext(taskId) {
  return request(`${taskPath(taskId)}/context`)
}

export function getPlanDraft(taskId) {
  return request(planPath(taskId))
}

export function savePlanDraft(taskId, payload) {
  return request(planPath(taskId), {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  })
}

export function publishPlan(taskId, lockVersion) {
  return request(`${planPath(taskId)}/publish`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ lockVersion })
  })
}

export function getPlanVersions(taskId) {
  return request(versionsPath(taskId))
}

export function getPlanVersion(taskId, planId) {
  return request(`${versionsPath(taskId)}/${encodeURIComponent(planId)}`)
}
