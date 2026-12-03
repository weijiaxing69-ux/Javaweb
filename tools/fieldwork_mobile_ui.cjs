const {chromium}=require('playwright'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path')
;(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe',args:['--no-proxy-server']})
 const origin=process.env.SENZHI_MOBILE_UI||'http://127.0.0.1:5190',dir=path.resolve('runtime/mobile-ui');fs.mkdirSync(dir,{recursive:true})
 const page=await browser.newPage({viewport:{width:390,height:844},hasTouch:true}),errors=[],calls=[]
 page.on('pageerror',e=>errors.push(e.message));page.on('request',r=>calls.push([r.method(),r.url()]))
 const button=name=>page.locator('uni-button').filter({hasText:typeof name==='string'?new RegExp('^'+name+'$'):name})
 const go=route=>page.goto(origin+'/#/pages/modules/fieldwork/'+route)
 const checks=[];const pass=name=>{checks.push(name);console.log('PASS '+name)}
 try{
  await go('work-areas/list');await page.locator('input').nth(0).fill('fw_manager_a');await page.locator('input').nth(1).fill('123456');await button('登录').click();await page.locator('.record').first().waitFor()
  assert.ok(calls.some(([m,u])=>m==='POST'&&u.endsWith('/api/identity/session')));pass('shared login and scoped work-area list')
  const first=page.locator('.record').first(),countButton=first.locator('uni-button').filter({hasText:/项任务$/}),expected=parseInt(await countButton.innerText())
  await countButton.click();await page.waitForURL(/tasks\/list\?workAreaId=/);await page.locator('.fw-mobile>.title').filter({hasText:'调查任务'}).waitFor();await page.waitForFunction(n=>document.querySelector('.pagination')?.innerText.includes('共'+n+'条'),expected)
  pass('area task count opens filtered task list')
  await button('通知').click();await page.locator('.inbox').getByText(/第1页/).waitFor();assert.equal(await page.locator('.inbox .error').count(),0);pass('shared notification inbox')
  await go('work-areas/list');await page.locator('.record').first().waitFor();await button('地图').first().click();const canvas=page.locator('uni-canvas'),raw=page.locator('.boundary textarea');await canvas.waitFor();const original=JSON.parse(await raw.inputValue());assert.equal(await raw.getAttribute('maxlength'),'-1')
  await button('多边形').click();await canvas.tap({position:{x:70,y:65}});await canvas.tap({position:{x:210,y:75}});await button('取消重绘').click();assert.deepEqual(JSON.parse(await raw.inputValue()),original);pass('cancel polygon preserves original geometry')
  await button('矩形').click();await canvas.tap({position:{x:75,y:70}});await canvas.tap({position:{x:210,y:215}});await page.waitForFunction(old=>document.querySelector('.boundary textarea').value!==old,JSON.stringify(original));let value=JSON.parse(await raw.inputValue());assert.equal(value.type,'Polygon');assert.equal(value.coordinates[0].length,5);assert.notDeepEqual(value,original);assert.deepEqual(value.coordinates[0][0],value.coordinates[0][4]);pass('touch rectangle produces closed polygon')
  await canvas.scrollIntoViewIfNeeded();const box=await canvas.boundingBox(),points=value.coordinates[0],xs=points.map(p=>p[0]),ys=points.map(p=>p[1]),span=Math.max(Math.max(...xs)-Math.min(...xs),Math.max(...ys)-Math.min(...ys),.001)*1.3,cx=(Math.max(...xs)+Math.min(...xs))/2,cy=(Math.max(...ys)+Math.min(...ys))/2
  const x=box.x+box.width/2+(points[0][0]-cx)/span*box.width,y=box.y+box.height/2-(points[0][1]-cy)/span*box.height,cdp=await page.context().newCDPSession(page)
  await cdp.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{x,y}]});await cdp.send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:x+15,y:y+12}]});await cdp.send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});await page.waitForTimeout(100)
  const dragged=JSON.parse(await raw.inputValue());assert.notDeepEqual(dragged.coordinates[0][0],points[0]);assert.deepEqual(dragged.coordinates[0][0],dragged.coordinates[0][4]);pass('touch vertex drag preserves closure')
  await button('以资料中的中心生成圆形').click();await page.waitForFunction(()=>JSON.parse(document.querySelector('.boundary textarea').value).type==='Point');value=JSON.parse(await raw.inputValue());assert.equal(value.type,'Point');assert.equal(value.radiusMeters,200);pass('circle generation')
  await page.screenshot({path:path.join(dir,'boundary.png'),fullPage:true})
  await go('tasks/create');await page.locator('.form-field').first().waitFor();const leader=page.locator('.form-field').filter({hasText:'负责人 *'}).locator('uni-picker');await leader.click();assert.ok((await page.locator('.uni-picker-item').allTextContents()).includes('林地甲单位管理者'));pass('person picker options contain names')
  await page.screenshot({path:path.join(dir,'person-picker.png'),fullPage:true});await page.keyboard.press('Escape')
  await go('work-areas/list');await page.locator('.record').first().waitFor();await button('退出').click();await button('登录').waitFor();await page.locator('input').nth(0).fill('fw_worker_a');await page.locator('input').nth(1).fill('123456');await button('登录').click();await page.locator('.record').first().waitFor();await page.getByText('当前账号无修改和删除权限').waitFor();assert.equal(await button('新建').count(),0);pass('worker interface enforces read-only controls')
  await page.goto(origin+'/#/pages/profile/index');await button('检查服务连接').click();await page.getByText('服务及数据库连接正常',{exact:true}).waitFor();pass('profile connection check reaches database')
  assert.deepEqual(errors,[]);pass('no JavaScript errors');fs.writeFileSync(path.join(dir,'result.json'),JSON.stringify({passed:true,checks},null,2))
 }catch(error){console.error('Page errors:',errors);console.error('Current page:',(await page.locator('body').innerText()).slice(0,2500));await page.screenshot({path:path.join(dir,'failure.png'),fullPage:true});throw error}finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
