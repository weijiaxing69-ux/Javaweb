import {defineConfig} from 'vite'
import uni from '@dcloudio/vite-plugin-uni'
const plugin=typeof uni==='function'?uni:uni.default
export default defineConfig({
  plugins:[plugin()],
  server:{host:'0.0.0.0',port:5190,strictPort:true,proxy:{'/api':{target:process.env.SENZHI_MOBILE_BACKEND||'http://127.0.0.1:18080',changeOrigin:false}}}
})
