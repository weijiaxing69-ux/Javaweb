import { request } from '../http.js'

export function fieldwork(path, options = {}) {
  return request(path.startsWith('/api/') ? path : '/api/fieldwork' + path, options)
}
export const write = (path, method, body) => fieldwork(path, { method, body: JSON.stringify(body) })
