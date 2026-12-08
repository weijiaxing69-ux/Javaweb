// CSRF Token 只保存在当前页面内存中，刷新后重新从 /session 获取；
// 不写入 localStorage，降低 XSS 场景下被持久化窃取的风险。
let csrf = ''

export function resetKnowledgeSession() {
  csrf = ''
}

/**
 * 知识模块统一请求函数。
 * - 相对路径自动补 /api/knowledge 前缀；
 * - 带 body 时自动设置 JSON Content-Type；
 * - 已登录时自动附加 X-CSRF-Token；
 * - 401 时清空令牌并广播事件，页面收到后回到未登录状态。
 */
export async function knowledge(path, options = {}) {
  const response = await fetch(path.startsWith('/api/') ? path : '/api/knowledge' + path, {
    credentials: 'same-origin',
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(csrf ? { 'X-CSRF-Token': csrf } : {}),
      ...options.headers
    }
  })
  const body = await response.json().catch(() => null)
  if (!response.ok || body?.code !== 'OK') {
    const error = new Error(body?.message || `请求失败（${response.status}）`)
    error.status = response.status
    if (response.status === 401) {
      resetKnowledgeSession()
      // 使用自定义事件解耦：任何页面都可以监听，而不需要知道当前是哪个组件。
      window.dispatchEvent(new CustomEvent('senzhi:knowledge-expired'))
    }
    throw error
  }
  // 登录接口的 data.csrfToken 会被这里捕获，后续写请求自动使用。
  if (body.data?.csrfToken) csrf = body.data.csrfToken
  return body.data
}

/** 写请求快捷方法；body 为 undefined 时不发送请求体（如 DELETE）。 */
export const write = (path, method, body) =>
  knowledge(path, { method, body: body === undefined ? undefined : JSON.stringify(body) })
