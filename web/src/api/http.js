export async function request(path, options = {}) {
  const response = await fetch(path, { ...options, credentials: 'same-origin' })
  const body = (response.headers.get('content-type') || '').includes('application/json') ? await response.json() : null
  if (!response.ok) throw new Error(body?.message || `请求失败（${response.status}）`)
  if (!body || body.code !== 'OK') throw new Error(body?.message || '后端响应格式不符合约定')
  return body.data
}
