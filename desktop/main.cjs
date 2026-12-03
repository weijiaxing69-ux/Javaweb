const {app,BrowserWindow,Menu,dialog,shell,ipcMain}=require('electron')
const fs=require('node:fs'),path=require('node:path'),http=require('node:http'),net=require('node:net')
const {spawn}=require('node:child_process')
const {createUiServer}=require('./server.cjs')
app.setName('森知平台')
app.setPath('userData',process.env.SENZHI_DESKTOP_DATA&&path.isAbsolute(process.env.SENZHI_DESKTOP_DATA)?process.env.SENZHI_DESKTOP_DATA:path.join(app.getPath('appData'),'SenzhiDesktop'))
const primary=app.requestSingleInstanceLock()
let window,ui,child,booting=false,quitting=false,backendPort=18680,logStream
const appRoot=app.getAppPath(),resources=app.isPackaged?process.resourcesPath:path.join(appRoot,'resources')
const loadingFile=path.join(appRoot,'assets/loading.html')
const settingsFile=()=>path.join(app.getPath('userData'),'desktop-settings.json')
const logsDir=()=>path.join(app.getPath('userData'),'logs')
function log(message){logStream?.write(new Date().toISOString()+' '+message+'\n')}
function status(message,failed=false){window?.webContents.send('desktop:status',{message,failed});log(message)}
function settings(){
  const file=settingsFile()
  if(!fs.existsSync(file))fs.writeFileSync(file,JSON.stringify({backendPort:18680,database:{host:'127.0.0.1',port:3306,name:'senzhi',username:'senzhi_app',password:'123456'}},null,2))
  let value
  try{value=JSON.parse(fs.readFileSync(file,'utf8'))}catch{throw Error('数据库配置文件格式错误，请点击“数据库配置”检查JSON格式')}
  const db=value.database
  if(!db||!Number.isInteger(db.port)||db.port<1||db.port>65535||!Number.isInteger(value.backendPort)||value.backendPort<1024||value.backendPort>65535)throw Error('配置中的端口须为有效整数；应用服务端口须大于1023')
  if(!/^[a-zA-Z0-9_.-]+$/.test(db.host)||!/^[a-zA-Z0-9_]+$/.test(db.name)||typeof db.username!=='string'||typeof db.password!=='string')throw Error('数据库地址、库名或账号配置不正确')
  return value
}
function getJson(port,url,timeout=1500){return new Promise((resolve,reject)=>{const req=http.get({hostname:'127.0.0.1',port,path:url,timeout},res=>{let text='';res.on('data',d=>{text+=d;if(text.length>100000)req.destroy()});res.on('end',()=>{try{resolve({status:res.statusCode,body:JSON.parse(text)})}catch{reject(Error('Unexpected service response'))}})});req.on('timeout',()=>req.destroy(Error('Service timeout')));req.on('error',reject)})}
async function running(port){try{const result=await getJson(port,'/api/health');return result.body?.data?.application==='senzhi-backend'}catch{return false}}
async function available(port){return new Promise(resolve=>{const probe=net.createServer();probe.once('error',()=>resolve(false));probe.listen(port,'127.0.0.1',()=>probe.close(()=>resolve(true)))})}
async function databasePort(db){return new Promise((resolve,reject)=>{const socket=net.createConnection({host:db.host,port:db.port});socket.setTimeout(3000);socket.once('connect',()=>{socket.destroy();resolve()});socket.once('error',()=>reject(Error('无法连接本机MySQL，请启动MySQL服务或检查数据库配置')));socket.once('timeout',()=>{socket.destroy();reject(Error('数据库连接超时，请检查地址和端口'))})})}
function stopOwnedBackend(){if(child){child.removeAllListeners('exit');child.kill();child=null}}
async function boot(){
  if(booting||quitting)return
  booting=true
  try{
    await window.loadFile(loadingFile)
    status('正在检查本机数据库…')
    const config=settings();backendPort=config.backendPort
    await databasePort(config.database)
    if(!(await running(backendPort))){
      if(!(await available(backendPort)))throw Error('应用服务端口已被其他程序占用，请在数据库配置中更换backendPort')
      const java=path.join(resources,'jre/bin/java.exe'),war=path.join(resources,'backend/backend.war')
      if(!fs.existsSync(java)||!fs.existsSync(war))throw Error('应用运行文件不完整，请重新安装完整安装包')
      const db=config.database
      status('正在启动本地业务服务，首次打开约需10至30秒…')
      const runtime=path.join(app.getPath('userData'),'runtime');fs.mkdirSync(runtime,{recursive:true})
      const env={...process.env,DB_URL:`jdbc:mysql://${db.host}:${db.port}/${db.name}?serverTimezone=Asia/Shanghai&useUnicode=true&characterEncoding=UTF-8&connectTimeout=5000&socketTimeout=10000`,DB_USERNAME:db.username,DB_PASSWORD:db.password,SERVER_ADDRESS:'127.0.0.1',SERVER_PORT:String(backendPort)}
      child=spawn(java,['-Dfile.encoding=UTF-8','-jar',war,'--spring.profiles.active=desktop'],{cwd:runtime,env,windowsHide:true,stdio:['ignore','pipe','pipe']})
      child.stdout.on('data',data=>logStream.write(data));child.stderr.on('data',data=>logStream.write(data))
      child.on('error',e=>log('Java start failed: '+e.message))
      let exited=false;child.once('exit',code=>{exited=true;child=null;if(!quitting)status('本地服务已停止，请重试；详情可查看运行日志',true);log('Backend exit '+code)})
      const deadline=Date.now()+90000
      while(!(await running(backendPort))){if(exited)throw Error('本地服务启动失败，请查看运行日志');if(Date.now()>deadline)throw Error('业务服务启动超时，请查看日志后重试');await new Promise(r=>setTimeout(r,400))}
    }
    status('正在验证数据库与业务模块…')
    const readiness=await getJson(backendPort,'/api/fieldwork/status',20000).catch(()=>{throw Error('数据库验证超时，请检查MySQL账号密码和库名')})
    if(readiness.status!==200||readiness.body?.data?.database!=='UP')throw Error('数据库验证失败，请确认账号密码正确，并已导入课设SQL脚本')
    if(!ui)ui=await createUiServer(path.join(resources,'web'),()=>backendPort)
    status('启动完成，正在打开工作台…')
    await window.loadURL(ui.origin+'/fieldwork')
    window.show();window.focus()
  }catch(error){stopOwnedBackend();status(error.message,true)}finally{booting=false}
}
function allowed(url){return url===require('node:url').pathToFileURL(loadingFile).href||(ui&&new URL(url).origin===ui.origin)}
if(!primary)app.quit()
else{
 app.on('second-instance',()=>{if(window){if(window.isMinimized())window.restore();window.show();window.focus()}})
 app.whenReady().then(async()=>{
   fs.mkdirSync(logsDir(),{recursive:true});logStream=fs.createWriteStream(path.join(logsDir(),new Date().toISOString().slice(0,10)+'.log'),{flags:'a'})
   window=new BrowserWindow({width:1380,height:920,minWidth:960,minHeight:650,title:'森知平台',backgroundColor:'#f5f7f5',icon:path.join(appRoot,'assets/icon.png'),webPreferences:{preload:path.join(appRoot,'preload.cjs'),nodeIntegration:false,contextIsolation:true,sandbox:true}})
   window.webContents.setWindowOpenHandler(({url})=>{if(/^https?:\/\//.test(url))shell.openExternal(url);return {action:'deny'}})
   window.webContents.on('will-navigate',(event,url)=>{if(!allowed(url))event.preventDefault()})
   window.webContents.session.setPermissionRequestHandler((_contents,_permission,callback)=>callback(false))
   Menu.setApplicationMenu(Menu.buildFromTemplate([
     {label:'文件',submenu:[{label:'退出森知平台',click:()=>app.quit()}]},
     {label:'视图',submenu:[{label:'重新加载',accelerator:'Ctrl+R',click:()=>window.reload()},{role:'resetZoom',label:'实际大小'},{role:'zoomIn',label:'放大'},{role:'zoomOut',label:'缩小'},{type:'separator'},{role:'togglefullscreen',label:'全屏'}]},
     {label:'帮助',submenu:[{label:'数据库配置',click:()=>shell.openPath(settingsFile())},{label:'运行日志',click:()=>shell.openPath(logsDir())},{label:'关于森知平台',click:()=>dialog.showMessageBox(window,{type:'info',title:'森知平台',message:'森知野生动植物识别与知识服务平台',detail:'Windows桌面版 '+app.getVersion()+'\n当前已完成单位、项目、区域和任务基础管理。数据库使用本机MySQL。'})}]}
   ]))
   for(const [channel,handler] of [['desktop:retry',()=>boot()],['desktop:settings',()=>shell.openPath(settingsFile())],['desktop:logs',()=>shell.openPath(logsDir())]])ipcMain.handle(channel,(event)=>{if(event.sender!==window.webContents||!allowed(event.senderFrame.url))throw Error('Untrusted sender');return handler()})
   window.on('closed',()=>{window=null})
   await boot()
 })
 app.on('window-all-closed',()=>app.quit())
 app.on('before-quit',()=>{quitting=true;stopOwnedBackend();ui?.server.close();logStream?.end()})
 process.on('uncaughtException',error=>{log(error.stack||error.message);if(window)status('应用出现错误，请查看运行日志后重新启动',true)})
}
