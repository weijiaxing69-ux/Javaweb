import { createRouter, createWebHistory } from 'vue-router'
import modules from '../config/modules.json'
const views = import.meta.glob('../views/*/IndexView.vue')
const fieldworkView=()=>import('../views/fieldwork/FieldworkView.vue')
const fieldworkRoutes=['organizations','projects','work-areas','subareas','tasks'].flatMap(resource=>[
  {path:`/fieldwork/${resource}`,component:fieldworkView,meta:{resource,action:'list'}},
  {path:`/fieldwork/${resource}/new`,component:fieldworkView,meta:{resource,action:'create'}},
  {path:`/fieldwork/${resource}/:id`,component:fieldworkView,meta:{resource,action:'detail'}},
  {path:`/fieldwork/${resource}/:id/edit`,component:fieldworkView,meta:{resource,action:'edit'}}
])
export default createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: () => import('../views/home/HomeView.vue') },
    ...modules.map(m => ({ path: '/' + m.key, component:m.key==='fieldwork'?fieldworkView:views[`../views/${m.key}/IndexView.vue`] })),
    ...fieldworkRoutes,
    {path:'/fieldwork/organizations/:organizationId/members',component:fieldworkView,meta:{resource:'members',action:'list'}},
    {path:'/fieldwork/work-areas/:id/map',component:fieldworkView,meta:{resource:'work-areas',action:'map'}},
    { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue') }
  ]
})
