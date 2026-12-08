import { createApp } from 'vue'
import App from './App.vue'
import router from './router/index.js'
import './styles/main.css'

// Vue 应用入口：创建根组件，挂载路由，再渲染到 index.html 的 #app 节点。
createApp(App).use(router).mount('#app')
