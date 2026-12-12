import { request } from '../http.js'

// 图片使用 multipart/form-data 上传；浏览器会自动生成 boundary。
export function recognizeImage(file, scene) {
  const body = new FormData()
  body.append('image', file)
  body.append('scene', scene)

  return request('/api/recognition/image', { method: 'POST', body })
}

export function getRecentRecognitionTasks() {
  return request('/api/recognition/tasks')
}

export function recognizeAudio(file) {
  const body = new FormData()
  body.append('audio', file)
  return request('/api/recognition/audio', { method: 'POST', body })
}

export function getRecognitionTask(taskId) {
  return request(`/api/recognition/tasks/${taskId}`)
}
