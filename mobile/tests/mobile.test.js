import test from 'node:test'
import assert from 'node:assert/strict'
import {readFile} from 'node:fs/promises'
import {normalizeServer} from '../config/env.js'

// 单元测试只验证纯函数和请求封装，不依赖真实 uni-app 运行时。
test('服务地址允许局域网及域名，拒绝路径、凭据、无效端口', () => {
  assert.equal(normalizeServer(' http://192.168.1.2:8080/ '), 'http://192.168.1.2:8080')
  assert.equal(normalizeServer(''), '')
  for (const value of ['file:///x', 'http://user:pass@localhost', 'http://localhost/api', 'http://localhost:99999']) {
    assert.throws(() => normalizeServer(value))
  }
})

test('原生请求保存 Session 及 CSRF，切换服务和 401 清除凭据', async () => {
  let base = 'http://192.168.1.2:8080'
  let response
  let request
  let event
  globalThis.__mobileTest = {getApiBaseUrl: () => base, IS_H5: false}
  globalThis.uni = {
    request(options) {
      request = options
      options.success(response)
    },
    $emit(value) {
      event = value
    }
  }
  // http.js 直接 import env.js，Node 测试里用文本替换把它改成读取测试桩。
  const source = (await readFile(new URL('../services/http.js', import.meta.url), 'utf8'))
    .replace("import { getApiBaseUrl,IS_H5 } from '../config/env.js'", 'const {getApiBaseUrl,IS_H5}=globalThis.__mobileTest')
  const api = await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'))
  // 两种响应头形态都要能提取 JSESSIONID。
  assert.equal(api.readSessionCookie({header: {'Set-Cookie': ['a=b', 'JSESSIONID=abc; HttpOnly']}}), 'JSESSIONID=abc')
  assert.equal(api.readSessionCookie({cookies: [], header: {'set-cookie': 'JSESSIONID=header; Path=/'}}), 'JSESSIONID=header')

  // 登录响应返回 CSRF Token；后续写请求自动带 Cookie 和 Token。
  response = {statusCode: 200, cookies: ['JSESSIONID=abc; Path=/; HttpOnly'], data: {code: 'OK', data: {csrfToken: 'token'}}}
  await api.request('/api/knowledge/session', {method: 'POST'})
  response = {statusCode: 200, data: {code: 'OK', data: {}}}
  await api.request('/api/knowledge/chat-sessions', {method: 'POST'})
  assert.equal(request.header.Cookie, 'JSESSIONID=abc')
  assert.equal(request.header['X-CSRF-Token'], 'token')

  // 切换服务地址后必须清空旧凭证，防止把 A 服务器的 Cookie 发给 B 服务器。
  base = 'http://192.168.1.3:8080'
  await api.request('/api/knowledge/session')
  assert.equal(request.header.Cookie, undefined)
  assert.equal(request.header['X-CSRF-Token'], undefined)

  // 401 时广播过期事件，页面据此回到登录表单。
  response = {statusCode: 401, data: {message: '未登录'}}
  await assert.rejects(api.request('/api/knowledge/session'))
  assert.equal(event, 'senzhi:session-expired')
})
