import { API_BASE_URL } from '../config/env.js'
export function request(path, options = {}) {
  return new Promise((resolve, reject) => {
    uni.request({ ...options, url: API_BASE_URL + path, timeout: 15000, withCredentials: true,
      success(response) {
        if (response.statusCode >= 200 && response.statusCode < 300 && response.data?.code === 'OK') resolve(response.data.data)
        else reject(new Error(response.data?.message || `请求失败（${response.statusCode}）`))
      },
      fail(error) { reject(new Error(error.errMsg || '网络不可用')) }
    })
  })
}
