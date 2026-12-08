import {defineConfig} from 'vite'
import uni from '@dcloudio/vite-plugin-uni'
const plugin=typeof uni==='function'?uni:uni.default
export default defineConfig({
  plugins:[plugin()],
  server:{
    // 监听所有网卡，手机通过电脑局域网 IP 访问 H5 调试页。
    host:'0.0.0.0',
    port:5190,
    strictPort:true,
    // H5 的 /api 代理到本机后端，避免浏览器跨域；可用环境变量覆盖。
    proxy:{'/api':{target:process.env.SENZHI_MOBILE_BACKEND||'http://127.0.0.1:8080',changeOrigin:false}}
  }
})
