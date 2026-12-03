let csrf = ''
export async function fieldwork(path, options = {}) {
  const response = await fetch(path.startsWith('/api/') ? path : '/api/fieldwork' + path, {
    credentials: 'same-origin', ...options,
    headers: { ...(options.body ? { 'Content-Type': 'application/json' } : {}), ...(csrf ? { 'X-CSRF-Token': csrf } : {}), ...options.headers }
  })
  const body = await response.json()
  if (!response.ok || body.code !== 'OK') { const error = new Error(body.message || '请求失败'); error.status = response.status; throw error }
  if (body.data?.csrfToken) csrf = body.data.csrfToken
  return body.data
}
export const write = (path, method, body) => fieldwork(path, { method, body: JSON.stringify(body) })
