import { request } from '../http.js'

// 调用注册接口。角色、状态和用户 ID 由后端决定，前端不提交这些字段。
export function register(username, password, displayName, email) {
  return request('/api/identity/auth/register', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({ username, password, displayName, email })
  })
}

// 调用登录接口。登录成功后，后端会通过 Servlet HttpSession 保存用户 ID。
export function login(username, password) {
  return request('/api/identity/auth/login', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({
      username,
      password
    })
  })
}

// 查询当前登录用户和角色编码。
// 浏览器会自动携带 JSESSIONID，后端据此读取 HttpSession。
export function getCurrentUser() {
  return request('/api/identity/auth/me')
}

// 退出登录，让后端销毁当前 Session。
export function logout() {
  return request('/api/identity/auth/logout', {
    method: 'POST'
  })
}

// 提交专家认证申请。userId 和 status 不由前端提交，由后端从 Session 和业务规则确定。
export function submitExpertApplication(direction, biography) {
  return request('/api/identity/auth/expert-applications', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({
      direction,
      biography
    })
  })
}

// 查询当前用户最近一次专家认证申请及其审核状态。
export function getMyExpertApplication() {
  return request('/api/identity/auth/expert-applications/me')
}

// 查询审核通过后的当前专家资料；没有 EXPERT 角色时由后端返回 403。
export function getMyExpertProfile() {
  return request('/api/identity/auth/expert-profile/me')
}

// 更新当前用户自己的显示名称和邮箱。
export function updateMyProfile(displayName, email) {
  return request('/api/identity/auth/me', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ displayName, email })
  })
}

// 修改密码；成功后后端会使当前 Session 失效，需要重新登录。
export function changeMyPassword(oldPassword, newPassword) {
  return request('/api/identity/auth/me/password', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ oldPassword, newPassword })
  })
}

// 忘记密码：账号 + 注册邮箱验证后设置新密码。
export function resetPassword(username, email, newPassword) {
  return request('/api/identity/auth/reset-password', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, email, newPassword })
  })
}

// 管理员账号管理。
export function getAdminUsers() {
  return request('/api/identity/admin/users')
}

export function updateUserStatus(userId, status) {
  return request(`/api/identity/admin/users/${userId}/status`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status })
  })
}

export function grantUserRole(userId, roleCode) {
  return request(`/api/identity/admin/users/${userId}/roles`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ roleCode })
  })
}

export function revokeUserRole(userId, roleCode) {
  return request(`/api/identity/admin/users/${userId}/roles/${encodeURIComponent(roleCode)}`, {
    method: 'DELETE'
  })
}

// 管理员查询待审核的专家认证申请。
export function getPendingExpertApplications() {
  return request('/api/identity/admin/expert-applications/pending')
}

// 管理员审核申请。审核人 ID 由后端从 Session 获取。
export function reviewExpertApplication(applicationId, decision, reviewNote) {
  return request(`/api/identity/admin/expert-applications/${applicationId}/review`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({ decision, reviewNote })
  })
}
