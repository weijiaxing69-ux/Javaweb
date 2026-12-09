import { getApiBaseUrl } from '../config/env.js'

const COOKIE_KEY = 'senzhi-session-cookie'
const TOKEN_KEY = 'senzhi-session-csrf'
const ROLE_KEY = 'senzhi-session-role'
const IDENTITY_KEY = 'senzhi-session-identity'

const DEFAULT_IDENTITIES = {
  ORG_MANAGER: 'member6-demo',
  FIELD_WORKER: 'member6-field-worker',
  SYSTEM_ADMIN: 'member6-sample-admin'
}

function savedIdentityRole(identity) {
  if (identity === 'member6-sample-admin') return 'SYSTEM_ADMIN'
  if (identity === 'member6-field-worker' || identity.startsWith('member6-sample-worker')) return 'FIELD_WORKER'
  return 'ORG_MANAGER'
}

function isWeb() {
  try { return uni.getSystemInfoSync().uniPlatform === 'web' } catch { return false }
}

function responseCookies(response) {
  const list = []
  if (Array.isArray(response.cookies)) list.push(...response.cookies)
  const headers = response.header || {}
  const setCookie = headers['Set-Cookie'] || headers['set-cookie']
  if (Array.isArray(setCookie)) list.push(...setCookie)
  else if (setCookie) list.push(setCookie)

  const pairs = []
  for (const item of list) {
    const pair = String(item).split(';')[0].trim()
    if (pair.includes('=') && !pairs.includes(pair)) pairs.push(pair)
  }
  return pairs.join('; ')
}

function rememberResponse(response, path) {
  const cookie = responseCookies(response)
  if (cookie) uni.setStorageSync(COOKIE_KEY, cookie)

  // 普通 CRUD 响应也可能有 data.id；只有身份接口里的 id 才是当前用户编号。
  if (path !== '/api/execution/demo-session' && path !== '/api/identity/session') return
  const body = response.data
  const data = body && body.data
  if (data?.csrfToken) uni.setStorageSync(TOKEN_KEY, data.csrfToken)
  if (data?.id) uni.setStorageSync('senzhi-user-id', String(data.id))
  if (data?.identity) uni.setStorageSync(IDENTITY_KEY, data.identity)
  if (data?.role) uni.setStorageSync(ROLE_KEY, data.role)
}

function send(path, options = {}) {
  return new Promise((resolve, reject) => {
    const header = { ...(options.header || {}) }
    const cookie = uni.getStorageSync(COOKIE_KEY)
    const method = String(options.method || 'GET').toUpperCase()

    // 小程序不会像浏览器那样自动保存和附带 Cookie，所以从登录响应中取出 Session Cookie。
    if (cookie && !isWeb()) header.Cookie = cookie
    if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
      const csrf = uni.getStorageSync(TOKEN_KEY)
      if (csrf) header['X-CSRF-Token'] = csrf
    }

    uni.request({
      ...options,
      url: getApiBaseUrl() + path,
      method,
      header,
      timeout: options.timeout || 20000,
      withCredentials: true,
      success(response) {
        rememberResponse(response, path)
        const body = response.data
        if (response.statusCode >= 200 && response.statusCode < 300 && body?.code === 'OK') {
          resolve(body.data)
          return
        }
        const error = new Error(body?.message || `请求失败（${response.statusCode}）`)
        error.statusCode = response.statusCode
        error.code = body?.code
        reject(error)
      },
      fail(error) { reject(new Error(error.errMsg || '网络不可用')) }
    })
  })
}

export async function chooseDemoIdentity(role, identity) {
  const selectedRole = role || 'ORG_MANAGER'
  const selectedIdentity = identity || DEFAULT_IDENTITIES[selectedRole]
  const allowedRole = savedIdentityRole(selectedIdentity)
  if (allowedRole !== selectedRole) throw new Error('所选演示身份与工作角色不匹配。')

  const data = await send('/api/execution/demo-session', {
    method: 'POST',
    data: { role: selectedRole, identity: selectedIdentity },
    header: { 'Content-Type': 'application/json' }
  })
  if (!uni.getStorageSync(TOKEN_KEY)) throw new Error('服务器没有返回 CSRF Token，请重新选择身份。')
  if (!isWeb() && !uni.getStorageSync(COOKIE_KEY)) {
    throw new Error('小程序没有收到 Session Cookie；请确认后端已通过 HTTPS/开发者工具网络策略返回 Cookie。')
  }
  return data
}

async function ensureDemoSession(role, identity) {
  const selectedRole = role || 'ORG_MANAGER'
  const storedIdentity = uni.getStorageSync(IDENTITY_KEY) || uni.getStorageSync('senzhi-workflow-identity')
  let selectedIdentity = identity || storedIdentity
  if (!selectedIdentity || savedIdentityRole(selectedIdentity) !== selectedRole) {
    selectedIdentity = DEFAULT_IDENTITIES[selectedRole]
  }

  const sameSession = uni.getStorageSync(ROLE_KEY) === selectedRole
    && uni.getStorageSync(IDENTITY_KEY) === selectedIdentity
    && uni.getStorageSync(TOKEN_KEY)
    && (isWeb() || uni.getStorageSync(COOKIE_KEY))
  if (!sameSession) await chooseDemoIdentity(selectedRole, selectedIdentity)
  return { role: selectedRole, identity: selectedIdentity }
}

export async function request(path, options = {}) {
  const { workflowRole, workflowIdentity, ...requestOptions } = options
  const storedIdentity = uni.getStorageSync('senzhi-workflow-identity') || 'member6-demo'
  const role = workflowRole || savedIdentityRole(storedIdentity)
  const identity = workflowIdentity || storedIdentity
  const activeSession = await ensureDemoSession(role, identity)

  try {
    return await send(path, requestOptions)
  } catch (error) {
    // Session 超时或 CSRF 状态过期时，重新建立演示会话后重试一次。
    if (error.statusCode !== 401 && error.statusCode !== 403) throw error
    uni.removeStorageSync(COOKIE_KEY)
    uni.removeStorageSync(TOKEN_KEY)
    await chooseDemoIdentity(activeSession.role, activeSession.identity)
    return send(path, requestOptions)
  }
}

export async function uploadFile(path, filePath, workflowRole = 'FIELD_WORKER', fieldName = 'files') {
  await ensureDemoSession(workflowRole)
  const header = {}
  if (!isWeb()) header.Cookie = uni.getStorageSync(COOKIE_KEY)
  const csrf = uni.getStorageSync(TOKEN_KEY)
  if (csrf) header['X-CSRF-Token'] = csrf

  return new Promise((resolve, reject) => {
    uni.uploadFile({
      url: getApiBaseUrl() + path,
      filePath,
      name: fieldName,
      header,
      withCredentials: true,
      success(response) {
        let body = response.data
        if (typeof body === 'string') {
          try { body = JSON.parse(body) } catch { body = null }
        }
        if (response.statusCode >= 200 && response.statusCode < 300 && body?.code === 'OK') {
          resolve(body.data)
        } else {
          reject(new Error(body?.message || `上传失败（${response.statusCode}）`))
        }
      },
      fail(error) { reject(new Error(error.errMsg || '文件上传失败')) }
    })
  })
}

export function endDemoSession() {
  return request('/api/execution/demo-session', { method: 'DELETE' }).finally(() => {
    uni.removeStorageSync(COOKIE_KEY)
    uni.removeStorageSync(TOKEN_KEY)
    uni.removeStorageSync(ROLE_KEY)
    uni.removeStorageSync(IDENTITY_KEY)
    uni.removeStorageSync('senzhi-user-id')
  })
}
