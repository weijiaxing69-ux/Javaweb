// 后端地址只保存在本机 Storage 中，不写死在源码里。
// H5 同源访问时留空，由 Vite 代理 /api；App/小程序需要填写电脑局域网地址。
const STORAGE_KEY='senzhi.apiBaseUrl'
let browser=false
// #ifdef H5
browser=true
// #endif
export const IS_H5=browser

/** 校验并规范化服务地址：必须是 http(s)://主机[:端口]，不允许带路径或账号密码。 */
export function normalizeServer(value){
  const url=String(value||'').trim().replace(/\/+$/,'')
  if(!url)return ''
  if(!/^https?:\/\/(?:[a-zA-Z0-9.-]+|\[[0-9a-fA-F:]+\])(?::\d{1,5})?$/.test(url))throw new Error('请输入完整服务地址，如 http://电脑局域网IP:8080，不要包含路径或账号密码')
  const port=url.match(/:(\d+)$/)
  if(port&&(Number(port[1])<1||Number(port[1])>65535))throw new Error('服务端口须为1至65535')
  return url
}
export function getApiBaseUrl(){return uni.getStorageSync(STORAGE_KEY)||''}
export function setApiBaseUrl(value){const url=normalizeServer(value);uni.setStorageSync(STORAGE_KEY,url);uni.$emit?.('senzhi:server-changed');return url}
export function serverLabel(){return getApiBaseUrl()||(IS_H5?'当前站点（自动代理）':'尚未设置，请填写电脑局域网地址')}
