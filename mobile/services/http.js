import { getApiBaseUrl,IS_H5 } from '../config/env.js'

// 移动端运行环境与浏览器不同：
// - H5 由浏览器自动管理 Cookie；
// - App/小程序不会自动保存 Cookie，需要从响应头读取 JSESSIONID，再手动放进请求头。
// csrf 则来自登录接口返回的 csrfToken。
let cookie='',csrf='',server=null
export function clearCredentials(){cookie='';csrf=''}

/** 从 uni.request 的响应头中提取 JSESSIONID。 */
export function readSessionCookie(response){
  const headers=response.header||{},raw=response.cookies?.length?response.cookies:headers['Set-Cookie']||headers['set-cookie']||[]
  for(const value of Array.isArray(raw)?raw:[raw]){const match=String(value).match(/(?:^|,\s*)(JSESSIONID=[^;,]*)/i);if(match)return match[1]}
  return ''
}

/**
 * 统一请求函数。
 * 1. 服务地址变更时清空旧 Cookie/CSRF，避免账号串号；
 * 2. 非 H5 必须配置后端地址，且所有路径必须以 /api/ 开头；
 * 3. 自动附加 Cookie 和 X-CSRF-Token；
 * 4. 401 时清空凭证并广播 senzhi:session-expired，页面据此回到登录状态。
 */
export function request(path,options={}){
  const base=getApiBaseUrl()
  if(server!==base){server=base;clearCredentials()}
  if(!IS_H5&&!base)return Promise.reject(new Error('请先在登录页的“服务连接”设置电脑局域网地址'))
  if(!path.startsWith('/api/'))return Promise.reject(new Error('接口路径必须以/api/开头'))
  return new Promise((resolve,reject)=>uni.request({
    url:base+path,
    method:options.method||'GET',
    data:options.data,
    withCredentials:true,
    timeout:20000,
    header:{
      'Content-Type':'application/json',
      ...(!IS_H5&&cookie?{Cookie:cookie}:{}),
      ...(csrf?{'X-CSRF-Token':csrf}:{}),
      ...options.header
    },
    success(response){
      if(!IS_H5){const next=readSessionCookie(response);if(next)cookie=next}
      const body=response.data
      if(response.statusCode>=200&&response.statusCode<300&&body?.code==='OK'){
        // 登录/会话接口会返回新的 CSRF Token，后续写请求自动使用。
        if(body.data?.csrfToken)csrf=body.data.csrfToken
        resolve(body.data)
      }else{
        const error=new Error(body?.message||`请求失败（${response.statusCode}）`)
        error.status=response.statusCode
        if(response.statusCode===401){clearCredentials();uni.$emit?.('senzhi:session-expired')}
        reject(error)
      }
    },
    fail(error){
      reject(new Error((error.errMsg||'网络不可用')+'；请检查服务地址、电脑后端及同一局域网连接'))
    }
  }))
}
