import { request } from '../http.js'

const taskPath = taskId => `/api/execution/tasks/${encodeURIComponent(taskId)}`

/** 作业人员提交本次现场成果，任务转为待验收。 */
export function submitResults(taskId, summary) {
  return request(`${taskPath(taskId)}/submissions`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ summary })
  })
}

export function uploadSubmissionMedia(taskId, submissionId, files) {
  const body = new FormData()
  for (const file of files) body.append('files', file)
  return request(`${taskPath(taskId)}/submissions/${encodeURIComponent(submissionId)}/media`, { method: 'POST', body })
}

export function getSubmissions(taskId) {
  return request(`${taskPath(taskId)}/submissions`)
}

export function getAcceptance(taskId) {
  return request(`${taskPath(taskId)}/acceptance`)
}

/** 管理者验收：decision 为 APPROVE 或 RETURN，opinion 必填。 */
export function acceptTask(taskId, decision, opinion) {
  return request(`${taskPath(taskId)}/acceptance`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ decision, opinion })
  })
}
