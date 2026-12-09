// Real phone: replace localhost with your PC LAN address.
export const API_BASE_URL = 'http://127.0.0.1:8080'

export function getApiBaseUrl() {
  try {
    const saved = uni.getStorageSync('senzhi-api-base-url')
    return String(saved || API_BASE_URL).replace(/\/$/, '')
  } catch {
    return API_BASE_URL
  }
}

export function setApiBaseUrl(value) {
  const url = String(value || '').trim().replace(/\/$/, '')
  if (!/^https?:\/\//i.test(url)) throw new Error('请输入以 http:// 或 https:// 开头的后端地址。')
  uni.setStorageSync('senzhi-api-base-url', url)
  // 主机变更后清除旧 Session，避免把旧地址的 Cookie 发给新地址。
  for (const key of ['senzhi-session-cookie', 'senzhi-session-csrf', 'senzhi-session-role', 'senzhi-session-identity', 'senzhi-user-id']) {
    uni.removeStorageSync(key)
  }
  return url
}
