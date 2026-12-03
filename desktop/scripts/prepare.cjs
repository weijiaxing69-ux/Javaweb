const fs=require('node:fs'),path=require('node:path'),{spawnSync,execFileSync}=require('node:child_process')
const desktop=path.resolve(__dirname,'..'),root=path.resolve(desktop,'..'),resources=path.join(desktop,'resources')
function executable(name){try{return execFileSync('where.exe',[name],{encoding:'utf8'}).trim().split(/\r?\n/)[0]}catch{return null}}
const java=executable('java.exe')
const javaHome=process.env.SENZHI_JAVA_HOME||(java&&path.dirname(path.dirname(java)))
const maven=process.env.SENZHI_MAVEN||executable('mvn.cmd')||'D:/IntelliJ IDEA 2025.3.2/plugins/maven/lib/maven3/bin/mvn.cmd'
if(!javaHome||!fs.existsSync(path.join(javaHome,'bin/jlink.exe')))throw Error('请安装含jlink的JDK17+，或设置SENZHI_JAVA_HOME')
if(!fs.existsSync(maven))throw Error('请配置Maven，或设置SENZHI_MAVEN为mvn.cmd绝对路径')
function run(command,args,cwd=root){const result=spawnSync(command.endsWith('.cmd')?'"'+command+'"':command,args,{cwd,env:{...process.env,JAVA_HOME:javaHome},stdio:'inherit',shell:command.endsWith('.cmd')});if(result.status!==0)throw Error('Build failed: '+command)}
fs.mkdirSync(resources,{recursive:true})
if(!process.env.SENZHI_SKIP_BUILD){
 run(maven,['-B','-ntp','-pl','backend','-DskipTests','package'])
 run(executable('npm.cmd'),['run','build'],path.join(root,'web'))
}
fs.cpSync(path.join(root,'web/dist'),path.join(resources,'web'),{recursive:true})
fs.mkdirSync(path.join(resources,'backend'),{recursive:true})
fs.copyFileSync(path.join(root,'backend/target/senzhi-backend-0.1.0-SNAPSHOT.war'),path.join(resources,'backend/backend.war'))
fs.cpSync(path.join(root,'database/schema'),path.join(resources,'database/schema'),{recursive:true})
fs.cpSync(path.join(root,'database/seeds'),path.join(resources,'database/seeds'),{recursive:true})
const runtime=path.join(resources,'jre')
if(!fs.existsSync(path.join(runtime,'bin/java.exe'))){
 run(path.join(javaHome,'bin/jlink.exe'),['--add-modules','java.base,java.sql,java.naming,java.management,java.instrument,java.desktop,java.security.jgss,java.net.http,java.rmi,java.xml,java.logging,java.compiler,jdk.compiler,jdk.unsupported,jdk.crypto.ec,jdk.charsets,jdk.security.auth,jdk.zipfs','--strip-debug','--no-header-files','--no-man-pages','--compress=2','--output',runtime])
}
if(!fs.existsSync(path.join(desktop,'assets/icon.ico')))throw Error('缺少应用图标assets/icon.ico')
console.log('Desktop resources ready: production Vue, Java backend, reduced Java runtime, database scripts.')
