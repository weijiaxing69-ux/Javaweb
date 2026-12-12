// 地图组件共用一个 JSAPI 加载器，避免每个页面各自插入高德脚本。
const SCRIPT_ID = 'senzhi-amap-jsapi'
const CALLBACK_NAME = '__senzhiAmapReady'
let loadingPromise = null

export function loadAmap() {
  if (window.AMap) return Promise.resolve(window.AMap)
  if (loadingPromise) return loadingPromise

  const key = import.meta.env.VITE_AMAP_JS_KEY?.trim()
  const securityCode = import.meta.env.VITE_AMAP_SECURITY_JS_CODE?.trim()

  if (!key) return Promise.reject(new Error('未配置高德 JS API Key，请检查 web/.env.local。'))
  if (!securityCode) return Promise.reject(new Error('未配置高德 JS API 安全密钥，请检查 web/.env.local。'))

  // 高德要求安全密钥和 Web 端 JSAPI Key 在加载地图脚本前设置。
  window._AMapSecurityConfig = { securityJsCode: securityCode }
  window.forceWebGL = true

  loadingPromise = new Promise((resolve, reject) => {
    let script = document.getElementById(SCRIPT_ID)
    let timer = null
    let finished = false

    function cleanUp() {
      window.clearTimeout(timer)
      if (window[CALLBACK_NAME]) delete window[CALLBACK_NAME]
    }

    function fail(message, removeScript = false) {
      if (finished) return
      finished = true
      cleanUp()
      if (removeScript) script?.remove()
      loadingPromise = null
      reject(new Error(message))
    }

    function ready() {
      if (finished) return
      if (!window.AMap) {
        fail('高德脚本已返回，但地图对象没有初始化。请检查浏览器控制台中的 JSAPI 鉴权错误。', true)
        return
      }
      finished = true
      if (script) script.dataset.senzhiAmapState = 'loaded'
      cleanUp()
      resolve(window.AMap)
    }

    // 上一次加载失败时可能留下了 script 标签；避免监听一个已经错过的 error 事件。
    if (script && script.dataset.senzhiAmapState !== 'loading') {
      script.remove()
      script = null
    }

    window[CALLBACK_NAME] = ready

    if (!script) {
      script = document.createElement('script')
      script.id = SCRIPT_ID
      script.async = true
      script.dataset.senzhiAmapState = 'loading'

      const url = new URL('https://webapi.amap.com/maps')
      url.searchParams.set('v', '2.0')
      url.searchParams.set('key', key)
      url.searchParams.set('plugin', 'AMap.Scale,AMap.ToolBar')
      url.searchParams.set('callback', CALLBACK_NAME)
      script.src = url.toString()
    }

    script.addEventListener('load', () => {
      if (window.AMap) ready()
      else {
        // 某些浏览器会先触发 load，再执行异步回调；给回调一个短暂完成时间。
        window.setTimeout(() => {
          if (!finished && !window.AMap) {
            fail('高德脚本已加载，但地图对象不可用。请检查 Key 类型、安全密钥和域名白名单。', true)
          }
        }, 100)
      }
    }, { once: true })

    script.addEventListener('error', () => {
      fail('高德地图脚本加载失败。请检查网络，并确认使用 Web 端（JSAPI）Key、配套安全密钥及当前访问域名白名单。', true)
    }, { once: true })

    timer = window.setTimeout(() => {
      fail('等待高德地图脚本超时。请检查网络或高德服务状态。', true)
    }, 20000)

    if (!script.isConnected) document.head.appendChild(script)
  }).catch(error => {
    // Promise 失败后允许用户刷新页面或切换页面时重新加载地图。
    loadingPromise = null
    throw error
  })

  return loadingPromise
}
