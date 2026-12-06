import { createRouter, createWebHistory } from 'vue-router'
import modules from '../config/modules.json'
const views = import.meta.glob('../views/*/IndexView.vue')
export default createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: () => import('../views/home/HomeView.vue') },
    ...modules.map(m => ({ path: '/' + m.key, component: views[`../views/${m.key}/IndexView.vue`] })),
    { path: '/execution/tasks/:taskId/plan', component: () => import('../views/execution/TaskPlanView.vue') },
    { path: '/execution/tasks/:taskId/flights', component: () => import('../views/execution/FlightRecordsView.vue') },
    { path: '/execution/tasks/:taskId/field', component: () => import('../views/execution/FieldExecutionView.vue') },
    { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue') }
  ]
})
