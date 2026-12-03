import test from 'node:test'
import assert from 'node:assert/strict'
import {readFile} from 'node:fs/promises'
import {fieldChoices,selectField} from '../components/fieldwork/options.js'
import {polygon,rectangle,parseGeometry,ring} from '../components/fieldwork/geometry.js'
import {normalizeServer} from '../config/env.js'
test('人员选择显示姓名，分区可清空且限定所属作业区',()=>{
  assert.equal(fieldChoices({source:'users',type:'select'},{users:[{id:'u1',displayName:'张三'}]}, {},{} )[1].name,'张三')
  const choices=fieldChoices({source:'subareas',type:'select',key:'subareaId'},{subareas:[{id:'s1',workAreaId:'a'},{id:'s2',workAreaId:'b'}]},{workAreaId:'a'}, {})
  assert.deepEqual(choices.map(x=>x.id),[null,'s1'])
})
test('切换作业区或项目清除旧分区，切换单位清除旧负责人及关联区域',()=>{
  const form={workAreaId:'a',subareaId:'s1',projectId:'p1',managerId:'u1',workAreaIds:['a']}
  selectField(form,{key:'workAreaId'},{id:'b',centerLongitude:120,centerLatitude:30});assert.equal(form.subareaId,null);assert.equal(form.centerLongitude,120)
  selectField(form,{key:'projectId'},{id:'p2'});assert.equal(form.workAreaId,null)
  selectField(form,{key:'organizationId'},{id:'o2'});assert.equal(form.managerId,null);assert.deepEqual(form.workAreaIds,[])
})
test('边界闭合、矩形面积与手工坐标校验',()=>{
  const value=polygon([[120,30],[121,30],[121,31]]);assert.deepEqual(value.coordinates[0][0],value.coordinates[0][3]);assert.deepEqual(parseGeometry(JSON.stringify(value)),value)
  assert.equal(rectangle([120,30],[121,31]).coordinates[0].length,5)
  assert.throws(()=>rectangle([120,30],[120,31]));assert.throws(()=>polygon([[181,30],[120,30],[120,31]]))
  assert.throws(()=>parseGeometry('{"type":"Polygon","coordinates":[[[1,1],[2,1],[2,2],[3,3]]]}'))
  assert.equal(ring({type:'Point',coordinates:[120,30],radiusMeters:200}).length,65)
})
test('服务地址允许局域网及域名，拒绝路径、凭据、无效端口',()=>{
  assert.equal(normalizeServer(' http://192.168.1.2:18080/ '),'http://192.168.1.2:18080')
  assert.equal(normalizeServer(''),'')
  for(const value of ['file:///x','http://user:pass@localhost','http://localhost/api','http://localhost:99999'])assert.throws(()=>normalizeServer(value))
})
test('原生请求保存Session及CSRF，切换服务和401清除凭据',async()=>{
  let base='http://192.168.1.2:18080',response,request,event
  globalThis.__mobileTest={getApiBaseUrl:()=>base,IS_H5:false}
  globalThis.uni={request(options){request=options;options.success(response)},$emit(value){event=value}}
  const source=(await readFile(new URL('../services/http.js',import.meta.url),'utf8')).replace("import { getApiBaseUrl,IS_H5 } from '../config/env.js'",'const {getApiBaseUrl,IS_H5}=globalThis.__mobileTest')
  const api=await import('data:text/javascript;base64,'+Buffer.from(source).toString('base64'))
  assert.equal(api.readSessionCookie({header:{'Set-Cookie':['a=b','JSESSIONID=abc; HttpOnly']}}),'JSESSIONID=abc')
  assert.equal(api.readSessionCookie({cookies:[],header:{'set-cookie':'JSESSIONID=header; Path=/'}}),'JSESSIONID=header')
  response={statusCode:200,cookies:['JSESSIONID=abc; Path=/; HttpOnly'],data:{code:'OK',data:{csrfToken:'token'}}};await api.request('/api/identity/session',{method:'POST'})
  response={statusCode:200,data:{code:'OK',data:{}}};await api.request('/api/fieldwork/tasks',{method:'POST'});assert.equal(request.header.Cookie,'JSESSIONID=abc');assert.equal(request.header['X-CSRF-Token'],'token')
  base='http://192.168.1.3:18080';await api.request('/api/identity/me');assert.equal(request.header.Cookie,undefined);assert.equal(request.header['X-CSRF-Token'],undefined)
  response={statusCode:401,data:{message:'未登录'}};await assert.rejects(api.request('/api/identity/me'));assert.equal(event,'senzhi:session-expired')
})
