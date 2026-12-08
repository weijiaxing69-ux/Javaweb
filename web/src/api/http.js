/**
 * 极简 fetch 封装，只用于首页健康检查这类公开接口。
 * 业务接口请使用 api/knowledge/index.js，那里额外处理 CSRF 和 401。
 */
export async function request(path, options = {}) {
  // same-origin 让浏览器自动携带同源 Cookie，后端 Session 才能识别登录状态。
  const response = await fetch(path, { ...options, credentials: 'same-origin' })
  // 只有 JSON 响应才解析；HTML 错误页直接按状态码处理。
  const body = (response.headers.get('content-type') || '').includes('application/json') ? await response.json() : null
  if (!response.ok) throw new Error(body?.message || `请求失败（${response.status}）`)
  // 后端约定 code=OK 才算成功，避免把业务错误当成正常数据。
  if (!body || body.code !== 'OK') throw new Error(body?.message || '后端响应格式不符合约定')
  return body.data
}
