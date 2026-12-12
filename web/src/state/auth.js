import { reactive } from 'vue'
import { getCurrentUser } from '../api/identity/auth.js'
import { clearCsrfToken } from '../api/http.js'

/** 应用级登录状态，供路由、顶栏和登录后页面共享。 */
export const authState = reactive({
  user: null,
  ready: false
})

let restorePromise = null

/** 使用现有 Session 恢复登录用户；匿名状态也视为恢复完成。 */
export async function restoreSession() {
  if (authState.ready) return authState.user
  if (restorePromise) return restorePromise

  restorePromise = getCurrentUser()
    .then(user => {
      authState.user = user
      return user
    })
    .catch(() => {
      authState.user = null
      return null
    })
    .finally(() => {
      authState.ready = true
      restorePromise = null
    })

  return restorePromise
}

/** 登录接口成功后更新全局状态。 */
export function setCurrentUser(user) {
  clearCsrfToken()
  authState.user = user
  authState.ready = true
}

/** 退出或Session失效时清除全局身份。 */
export function clearCurrentUser() {
  clearCsrfToken()
  authState.user = null
  authState.ready = true
}
