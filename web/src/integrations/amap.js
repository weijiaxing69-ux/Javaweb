const SCRIPT_ID = 'senzhi-amap-jsapi'
const CALLBACK_NAME = '__senzhiAmapReady'
let loadingPromise

export function loadAmap() {
  if (window.AMap) return Promise.resolve(window.AMap)
  if (loadingPromise) return loadingPromise

  const key = import.meta.env.VITE_AMAP_JS_KEY?.trim()
  const securityCode = import.meta.env.VITE_AMAP_SECURITY_JS_CODE?.trim()
  if (!key || !securityCode) {
    return Promise.reject(new Error('高德地图未配置。请在 web/.env.local 设置 JS API Key 和安全密钥。'))
  }

  window._AMapSecurityConfig = { securityJsCode: securityCode }
  loadingPromise = new Promise((resolve, reject) => {
    const existing = document.getElementById(SCRIPT_ID)
    existing?.remove()
    const script = document.createElement('script')
    let settled = false
    const finish = (error) => {
      if (settled) return
      settled = true
      window.clearTimeout(timer)
      delete window[CALLBACK_NAME]
      if (error) {
        script.remove()
        loadingPromise = undefined
        reject(error)
      } else resolve(window.AMap)
    }

    window[CALLBACK_NAME] = () => window.AMap
      ? finish()
      : finish(new Error('高德地图脚本已加载，但地图对象不可用。'))

    const url = new URL('https://webapi.amap.com/maps')
    url.searchParams.set('v', '2.0')
    url.searchParams.set('key', key)
    url.searchParams.set('plugin', 'AMap.Scale,AMap.ToolBar')
    url.searchParams.set('callback', CALLBACK_NAME)
    script.id = SCRIPT_ID
    script.async = true
    script.src = url.toString()
    script.onerror = () => finish(new Error('高德地图加载失败，请检查网络、Key 类型和域名白名单。'))
    const timer = window.setTimeout(() => finish(new Error('高德地图加载超时。')), 20000)
    document.head.appendChild(script)
  })
  return loadingPromise
}
