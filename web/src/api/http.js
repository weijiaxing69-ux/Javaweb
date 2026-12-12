let csrfToken = ''
let csrfRequest = null

async function currentCsrfToken() {
  if (csrfToken) return csrfToken
  if (!csrfRequest) {
    csrfRequest = fetch('/api/identity/session', { credentials: 'same-origin' })
      .then(async response => {
        if (!response.ok) return ''
        const body = await response.json()
        csrfToken = body?.data?.csrfToken || ''
        return csrfToken
      })
      .catch(() => '')
      .finally(() => { csrfRequest = null })
  }
  return csrfRequest
}

export function clearCsrfToken() {
  csrfToken = ''
}

export async function request(path, options = {}) {
  const method = (options.method || 'GET').toUpperCase()
  const headers = new Headers(options.headers || {})
  if (options.body != null && !(typeof FormData !== 'undefined' && options.body instanceof FormData)
      && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    const token = await currentCsrfToken()
    if (token && !headers.has('X-CSRF-Token')) headers.set('X-CSRF-Token', token)
  }
  const response = await fetch(path, { ...options, method, headers, credentials: 'same-origin' })
  const body = (response.headers.get('content-type') || '').includes('application/json') ? await response.json() : null
  if (!response.ok) {
    // 与成员5移动端约定一致，让页面能区分 401、403 和网络故障。
    const error = new Error(body?.message || `请求失败（${response.status}）`)
    error.status = response.status
    error.code = body?.code
    throw error
  }
  if (!body || body.code !== 'OK') throw new Error(body?.message || '后端响应格式不符合约定')
  if (body.data?.csrfToken) csrfToken = body.data.csrfToken
  return body.data
}
