import { request } from '../http.js'

// 本地演示只选择角色，不输入密码；正式登录接入后改由统一身份接口建立同类 Session。
export function chooseDemoIdentity(role, identity) {
  return request('/api/execution/demo-session', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ role, identity })
  })
}

export function endSession() {
  return request('/api/execution/demo-session', { method: 'DELETE' })
}
