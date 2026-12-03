const http=require('node:http')
const fs=require('node:fs')
const path=require('node:path')

const CSP="default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'none'"
const MIME={'.html':'text/html; charset=utf-8','.js':'text/javascript; charset=utf-8','.css':'text/css; charset=utf-8','.svg':'image/svg+xml','.png':'image/png','.ico':'image/x-icon','.woff2':'font/woff2','.json':'application/json; charset=utf-8'}

/** Loopback-only static host and API proxy keep Session cookies on one origin. */
async function createUiServer(root,backendPort){
  const server=http.createServer((req,res)=>{
    const expected='127.0.0.1:'+server.address().port
    if(req.headers.host!==expected){res.writeHead(403);res.end('Forbidden host');return}
    let pathname
    try{pathname=decodeURIComponent(new URL(req.url,'http://'+expected).pathname)}catch{res.writeHead(400);res.end();return}
    if(pathname.startsWith('/api/')||pathname.startsWith('/teaching/')){
      const headers={...req.headers,host:'127.0.0.1:'+backendPort()}
      const upstream=http.request({hostname:'127.0.0.1',port:backendPort(),path:req.url,method:req.method,headers},response=>{
        res.writeHead(response.statusCode,{...response.headers,'content-security-policy':CSP});response.pipe(res)
      })
      upstream.setTimeout(30000,()=>upstream.destroy(new Error('Backend timeout')))
      upstream.on('error',()=>{if(!res.headersSent)res.writeHead(503,{'content-type':'application/json; charset=utf-8'});res.end(JSON.stringify({code:'BACKEND_UNAVAILABLE',message:'本地服务暂时不可用，请重新启动应用',data:null}))})
      req.on('aborted',()=>upstream.destroy());req.pipe(upstream);return
    }
    if(!['GET','HEAD'].includes(req.method)){res.writeHead(405);res.end();return}
    const base=path.resolve(root),target=path.resolve(root,'.'+pathname)
    if(target!==base&&!target.startsWith(base+path.sep)){res.writeHead(403);res.end();return}
    let file=target
    try{if(!fs.statSync(file).isFile())file=path.join(base,'index.html')}catch{if(path.extname(pathname)){res.writeHead(404);res.end();return}file=path.join(base,'index.html')}
    if(!fs.existsSync(file)){res.writeHead(503);res.end('Application assets unavailable');return}
    res.writeHead(200,{'content-type':MIME[path.extname(file)]||'application/octet-stream','content-security-policy':CSP,'x-content-type-options':'nosniff','cache-control':'no-store'})
    if(req.method==='HEAD')res.end();else fs.createReadStream(file).pipe(res)
  })
  await new Promise((resolve,reject)=>{server.once('error',reject);server.listen(0,'127.0.0.1',resolve)})
  return {server,origin:'http://127.0.0.1:'+server.address().port}
}
module.exports={createUiServer}
