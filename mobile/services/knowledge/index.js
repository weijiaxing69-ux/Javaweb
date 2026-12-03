import { request } from '../http.js'

export function knowledge(path, method = 'GET', data) {
  return request(path.startsWith('/api/') ? path : '/api/knowledge' + path, { method, data })
}
