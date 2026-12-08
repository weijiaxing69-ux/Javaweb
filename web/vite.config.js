import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发服务器固定 5173 端口；/api 和 /teaching 都代理到 Spring Boot，
// 这样浏览器同源访问，Session Cookie 和 CSRF 逻辑与生产环境一致。
export default defineConfig({
  plugins: [vue()],
  server: { port: 5173, strictPort: true, proxy: {
    '/api': { target: process.env.BACKEND_URL || 'http://127.0.0.1:8080', changeOrigin: true },
    '/teaching': { target: process.env.BACKEND_URL || 'http://127.0.0.1:8080', changeOrigin: true }
  } }
})
