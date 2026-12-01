import { createRouter, createWebHistory } from 'vue-router'
import modules from '../config/modules.json'
const views = import.meta.glob('../views/*/IndexView.vue')
export default createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: () => import('../views/home/HomeView.vue') },
    ...modules.map(m => ({ path: '/' + m.key, component: views[`../views/${m.key}/IndexView.vue`] })),
    { path: '/recognition/samples', component: () => import('../views/recognition/SamplesListView.vue') },
    { path: '/recognition/samples/new', component: () => import('../views/recognition/SampleFormView.vue') },
    { path: '/recognition/samples/:sampleId/edit', component: () => import('../views/recognition/SampleFormView.vue') },
    { path: '/recognition/samples/:sampleId', component: () => import('../views/recognition/SampleDetailView.vue') },
    { path: '/recognition/observations', component: () => import('../views/recognition/ObservationsListView.vue') },
    { path: '/recognition/observations/new', component: () => import('../views/recognition/ObservationFormView.vue') },
    { path: '/recognition/observations/:observationId/edit', component: () => import('../views/recognition/ObservationFormView.vue') },
    { path: '/recognition/observations/:observationId', component: () => import('../views/recognition/ObservationDetailView.vue') },
    { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue') }
  ]
})
