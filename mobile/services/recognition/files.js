import { API_BASE_URL } from '../../config/env.js'

export function uploadFile(filePath) {
  return new Promise((resolve, reject) => {
    uni.uploadFile({
      url: `${API_BASE_URL}/api/recognition/files`,
      filePath,
      name: 'file',
      withCredentials: true,
      success(response) {
        let body
        try {
          body = typeof response.data === 'string' ? JSON.parse(response.data) : response.data
        } catch {
          reject(new Error('后端返回格式不正确'))
          return
        }
        if (response.statusCode >= 200 && response.statusCode < 300 && body?.code === 'OK') resolve(body.data)
        else reject(new Error(body?.message || `上传失败（${response.statusCode}）`))
      },
      fail(error) {
        reject(new Error(error.errMsg || '上传失败'))
      }
    })
  })
}

export function fileContentUrl(fileId) {
  return `${API_BASE_URL}/api/recognition/files/${encodeURIComponent(fileId)}/content`
}
