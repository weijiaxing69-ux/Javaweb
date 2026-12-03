let csrf = ''

export function resetKnowledgeSession() {
  csrf = ''
}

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
      window.dispatchEvent(new CustomEvent('senzhi:knowledge-expired'))
    }
    throw error
  }
  if (body.data?.csrfToken) csrf = body.data.csrfToken
  return body.data
}

export const write = (path, method, body) =>
  knowledge(path, { method, body: body === undefined ? undefined : JSON.stringify(body) })
