import App from './App'
import { createSSRApp } from 'vue'

// uni-app 固定入口：无论是 H5、App 还是小程序，都从这里创建 Vue 应用实例。
export function createApp() { return { app: createSSRApp(App) } }
