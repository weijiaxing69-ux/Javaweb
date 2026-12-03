const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),os=require('node:os'),path=require('node:path'),http=require('node:http')
const {createUiServer}=require('../server.cjs')
function request(origin,url,headers={}){return new Promise((resolve,reject)=>{http.get(origin+url,{headers},res=>{let body='';res.on('data',d=>body+=d);res.on('end',()=>resolve({status:res.statusCode,headers:res.headers,body}))}).on('error',reject)})}
test('production routing, CSP and host isolation',async()=>{
 const dir=fs.mkdtempSync(path.join(os.tmpdir(),'senzhi-ui-'));fs.writeFileSync(path.join(dir,'index.html'),'<h1>森知</h1>')
 const {server,origin}=await createUiServer(dir,()=>1)
 try{assert.equal((await request(origin,'/fieldwork/tasks/1')).status,200);assert.equal((await request(origin,'/missing.js')).status,404);assert.equal((await request(origin,'/',{host:'attacker.example'})).status,403);assert.ok((await request(origin,'/')).headers['content-security-policy'].includes("script-src 'self'"));assert.equal((await request(origin,'/api/health')).status,503)}finally{await new Promise(resolve=>server.close(resolve));fs.rmSync(dir,{recursive:true})}
})
