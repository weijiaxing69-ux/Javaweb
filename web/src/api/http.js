// 统一的 HTTP 请求入口：各业务 API 都通过这里发送请求和处理响应。
export async function request(path, options = {}) {
  const headers = new Headers(options.headers || {})
  // 身份由服务端 Session 保存，浏览器用 Cookie 自动带上；写请求再带 CSRF Token。
  const csrfToken = typeof localStorage === 'undefined' ? '' : localStorage.getItem('senzhi.csrfToken') || ''
  if (csrfToken) headers.set('X-CSRF-Token', csrfToken)
  // options 可提供 method、body 等；same-origin 会让浏览器附带当前站点的 Session Cookie。
  const response = await fetch(path, { ...options, headers, credentials: 'same-origin' })
  // JSON 接口统一读取响应；文件下载等非 JSON 响应会得到 null。
  const body = (response.headers.get('content-type') || '').includes('json') ? await response.json() : null
  if (!response.ok) throw new Error(body?.message || body?.detail || `请求失败（${response.status}）`)
  // 当前 API 约定为 { code: 'OK', data: ... }，调用方只拿到 data。
  if (!body || body.code !== 'OK') throw new Error(body?.message || '后端响应格式不符合约定')
  if (body.data?.csrfToken && typeof localStorage !== 'undefined') {
    localStorage.setItem('senzhi.csrfToken', body.data.csrfToken)
  }
  return body.data
}
