import { request } from '../http.js'

/**
 * 知识模块接口封装。
 * 传入短路径时自动补 /api/knowledge 前缀；method 默认 GET。
 * 返回 Promise，直接拿到后端 ApiResponse.data。
 */
export function knowledge(path, method = 'GET', data) {
  return request(path.startsWith('/api/') ? path : '/api/knowledge' + path, { method, data })
}
