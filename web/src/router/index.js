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
// 成员4（community）路由：静态 /new 在动态 /:id 之前，避免被动态段吞掉
const communityRoutes=[
  {path:'/community/posts',component:()=>import('../views/community/PostsListView.vue')},
  {path:'/community/posts/new',component:()=>import('../views/community/PostsFormView.vue')},
  {path:'/community/posts/:postId',component:()=>import('../views/community/PostsDetailView.vue')},
  {path:'/community/posts/:postId/edit',component:()=>import('../views/community/PostsEditView.vue')},
  {path:'/community/reports',component:()=>import('../views/community/ReportsListView.vue')},
  {path:'/community/reports/:reportId',component:()=>import('../views/community/ReportsDetailView.vue')},
  {path:'/community/content-reviews',component:()=>import('../views/community/ContentReviewsListView.vue')},
  {path:'/community/content-reviews/:reviewId',component:()=>import('../views/community/ContentReviewsDetailView.vue')},
  {path:'/community/expert-apply',component:()=>import('../views/community/ExpertApplyView.vue')},
  {path:'/community/expert-applications',component:()=>import('../views/community/ExpertApplicationsListView.vue')},
  {path:'/community/expert-applications/:applicationId',component:()=>import('../views/community/ExpertApplicationsDetailView.vue')},
  {path:'/community/experts',component:()=>import('../views/community/ExpertsListView.vue')},
  {path:'/community/experts/:expertId',component:()=>import('../views/community/ExpertsDetailView.vue')},
  {path:'/community/expert-questions',component:()=>import('../views/community/ExpertQuestionsListView.vue')},
  {path:'/community/expert-questions/new',component:()=>import('../views/community/ExpertQuestionsFormView.vue')},
  {path:'/community/expert-questions/:questionId',component:()=>import('../views/community/ExpertQuestionsDetailView.vue')},
  {path:'/community/verifications',component:()=>import('../views/community/VerificationsListView.vue')},
  {path:'/community/verifications/:verificationId',component:()=>import('../views/community/VerificationsDetailView.vue')}
]
export default createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: () => import('../views/home/HomeView.vue') },
    ...modules.map(m => ({ path: '/' + m.key, component:m.key==='fieldwork'?fieldworkView:views[`../views/${m.key}/IndexView.vue`] })),
    ...fieldworkRoutes,
    ...communityRoutes,
    {path:'/fieldwork/organizations/:organizationId/members',component:fieldworkView,meta:{resource:'members',action:'list'}},
    {path:'/fieldwork/work-areas/:id/map',component:fieldworkView,meta:{resource:'work-areas',action:'map'}},
    { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue') }
  ]
})
