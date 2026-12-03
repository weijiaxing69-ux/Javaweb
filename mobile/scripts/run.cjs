const path=require('node:path'),{spawnSync}=require('node:child_process')
const root=path.resolve(__dirname,'..'),mode=process.argv[2],platform=process.argv[3]||'h5'
if(!['dev','build'].includes(mode)||!['h5','app','mp-weixin'].includes(platform))throw Error('Unsupported build target')
const args=[path.join(root,'node_modules/@dcloudio/vite-plugin-uni/bin/uni.js')]
if(mode==='build')args.push('build');args.push('-p',platform)
const env={...process.env,UNI_INPUT_DIR:root,UNI_CLI_CONTEXT:root,UNI_OUTPUT_DIR:path.join(root,'unpackage/dist',mode,platform)}
const result=spawnSync(process.execPath,args,{cwd:root,env,stdio:'inherit'});if(result.error)console.error(result.error.message);process.exit(result.status??1)
