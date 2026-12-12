import { request } from '../http.js'

export function uploadFile(file) {
  const form = new FormData()
  form.append('file', file)
  return request('/api/recognition/files', { method: 'POST', body: form })
}

export function getFileInfo(fileId) {
  return request(`/api/recognition/files/${encodeURIComponent(fileId)}`)
}

export function fileContentUrl(fileId) {
  return `/api/recognition/files/${encodeURIComponent(fileId)}/content`
}
