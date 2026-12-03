import { createRouter, createWebHistory } from 'vue-router'
import modules from '../config/modules.json'
const views = import.meta.glob('../views/*/IndexView.vue')
const fieldworkView=()=>import('../views/fieldwork/FieldworkView.vue')
const knowledgeView=()=>import('../views/knowledge/KnowledgeView.vue')
const fieldworkRoutes=['organizations','projects','work-areas','subareas','tasks'].flatMap(resource=>[
  {path:`/fieldwork/${resource}`,component:fieldworkView,meta:{resource,action:'list'}},
  {path:`/fieldwork/${resource}/new`,component:fieldworkView,meta:{resource,action:'create'}},
  {path:`/fieldwork/${resource}/:id`,component:fieldworkView,meta:{resource,action:'detail'}},
  {path:`/fieldwork/${resource}/:id/edit`,component:fieldworkView,meta:{resource,action:'edit'}}
])
const knowledgeRoutes=[
  {path:'/knowledge',component:knowledgeView,children:[
    {path:'',component:()=>import('../views/knowledge/KnowledgeHome.vue')},
    {path:'taxa',component:()=>import('../views/knowledge/TaxonPanel.vue')},
    {path:'species',component:()=>import('../views/knowledge/SpeciesList.vue')},
    {path:'species/new',component:()=>import('../views/knowledge/SpeciesEditor.vue')},
    {path:'species/:id',component:()=>import('../views/knowledge/SpeciesDetail.vue')},
    {path:'species/:id/edit',component:()=>import('../views/knowledge/SpeciesEditor.vue')},
    {path:'species/:id/graph',component:()=>import('../views/knowledge/GraphPanel.vue')},
    {path:'articles',component:()=>import('../views/knowledge/ArticleList.vue')},
    {path:'articles/new',component:()=>import('../views/knowledge/ArticleEditor.vue')},
    {path:'articles/:id',component:()=>import('../views/knowledge/ArticleDetail.vue')},
    {path:'articles/:id/edit',component:()=>import('../views/knowledge/ArticleEditor.vue')},
    {path:'favorites',component:()=>import('../views/knowledge/FavoriteList.vue')},
    {path:'relations',component:()=>import('../views/knowledge/RelationPanel.vue')},
    {path:'entities',component:()=>import('../views/knowledge/EntityPanel.vue')},
    {path:'chat',component:()=>import('../views/knowledge/ChatList.vue')},
    {path:'chat/:id',component:()=>import('../views/knowledge/ChatRoom.vue')}
  ]}
]
export default createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: () => import('../views/home/HomeView.vue') },
    ...modules.filter(m => m.key !== 'knowledge').map(m => ({ path: '/' + m.key, component:m.key==='fieldwork'?fieldworkView:views[`../views/${m.key}/IndexView.vue`] })),
    ...fieldworkRoutes,
    ...knowledgeRoutes,
    {path:'/fieldwork/organizations/:organizationId/members',component:fieldworkView,meta:{resource:'members',action:'list'}},
    {path:'/fieldwork/work-areas/:id/map',component:fieldworkView,meta:{resource:'work-areas',action:'map'}},
    { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue') }
  ]
})
