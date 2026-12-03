import { getApiBaseUrl,IS_H5 } from '../config/env.js'
let cookie='',csrf='',server=null
export function clearCredentials(){cookie='';csrf=''}
export function readSessionCookie(response){
  const headers=response.header||{},raw=response.cookies?.length?response.cookies:headers['Set-Cookie']||headers['set-cookie']||[]
  for(const value of Array.isArray(raw)?raw:[raw]){const match=String(value).match(/(?:^|,\s*)(JSESSIONID=[^;,]*)/i);if(match)return match[1]}
  return ''
}
export function request(path,options={}){
  const base=getApiBaseUrl();if(server!==base){server=base;clearCredentials()}
  if(!IS_H5&&!base)return Promise.reject(new Error('请先在“我的→服务连接”设置电脑局域网地址'))
  if(!path.startsWith('/api/'))return Promise.reject(new Error('接口路径必须以/api/开头'))
  return new Promise((resolve,reject)=>uni.request({url:base+path,method:options.method||'GET',data:options.data,withCredentials:true,timeout:20000,
    header:{'Content-Type':'application/json',...(!IS_H5&&cookie?{Cookie:cookie}:{}),...(csrf?{'X-CSRF-Token':csrf}:{}),...options.header},
    success(response){
      if(!IS_H5){const next=readSessionCookie(response);if(next)cookie=next}
      const body=response.data
      if(response.statusCode>=200&&response.statusCode<300&&body?.code==='OK'){if(body.data?.csrfToken)csrf=body.data.csrfToken;resolve(body.data)}
      else{const error=new Error(body?.message||`请求失败（${response.statusCode}）`);error.status=response.statusCode;if(response.statusCode===401){clearCredentials();uni.$emit?.('senzhi:session-expired')}reject(error)}
    },fail(error){reject(new Error((error.errMsg||'网络不可用')+'；请检查服务地址、电脑后端及同一局域网连接'))}
  }))
}
