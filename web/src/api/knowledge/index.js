import { clearCsrfToken, request } from '../http.js'
import { authState } from '../../state/auth.js'

/** Keep knowledge requests on the platform's shared Session and CSRF handling. */
export function resetKnowledgeSession() {
  clearCsrfToken()
}

export async function knowledge(path, options = {}) {
  try {
    const endpoint = path.startsWith('/api/') ? path : `/api/knowledge${path}`
    const prepared = { ...options }
    if (prepared.body != null && typeof prepared.body !== 'string'
        && !(typeof FormData !== 'undefined' && prepared.body instanceof FormData)) {
      prepared.body = JSON.stringify(prepared.body)
    }
    return await request(endpoint, prepared)
  } catch (error) {
    // 游客访问公开内容时也可能收到 401（例如个人收藏接口），
    // 只有已登录用户的会话失效才广播“登录过期”，避免游客被强制跳登录页。
    if (error.status === 401 && authState.user && typeof window !== 'undefined') {
      resetKnowledgeSession()
      window.dispatchEvent(new CustomEvent('senzhi:knowledge-expired'))
    }
    throw error
  }
}

export const write = (path, method, body) => knowledge(path, {
  method,
  ...(body === undefined ? {} : { body })
})

/** 统一批量删除：resource 取 taxa / species / articles / relations / favorites / chat-sessions。 */
export const batchDelete = (resource, ids) => write('/batch-delete', 'POST', { resource, ids })
