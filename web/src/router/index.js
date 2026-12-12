import { createRouter, createWebHistory } from 'vue-router'
import { workflowRole, homeForRole, roles } from '../auth/workflowRole.js'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', component: () => import('../views/auth/LoginView.vue'), meta: { public: true, title: '选择角色' } },
    { path: '/records', component: () => import('../views/execution/RecordsView.vue'), meta: { roles: Object.values(roles), title: '执行数据管理' } },
    { path: '/fieldwork', redirect: '/records' },
    { path: '/manager', redirect: '/manager/ground' },
    { path: '/manager/ground', component: () => import('../views/execution/ManagerHomeView.vue'), meta: { roles: [roles.manager], title: '地面调查计划', executionMethod: 'GROUND' } },
    { path: '/manager/drone', component: () => import('../views/execution/ManagerHomeView.vue'), meta: { roles: [roles.manager], title: '无人机巡查计划', executionMethod: 'DRONE' } },
    { path: '/manager/overview', component: () => import('../views/execution/OverviewView.vue'), meta: { roles: [roles.manager], title: '执行概览' } },
    { path: '/manager/ground/tasks/new', component: () => import('../views/execution/TaskCreateView.vue'), meta: { roles: [roles.manager], title: '从已有任务编制地面计划', executionMethod: 'GROUND' } },
    { path: '/manager/drone/tasks/new', component: () => import('../views/execution/TaskCreateView.vue'), meta: { roles: [roles.manager], title: '从已有任务编制无人机计划', executionMethod: 'DRONE' } },
    { path: '/manager/tasks/new', redirect: '/manager/ground/tasks/new' },
    { path: '/manager/tasks/:taskId/plan', component: () => import('../views/execution/TaskPlanView.vue'), meta: { roles: [roles.manager], title: '计划草稿与版本' } },
    { path: '/manager/tasks/:taskId/acceptance', component: () => import('../views/execution/AcceptanceView.vue'), meta: { roles: [roles.manager], title: '成果验收' } },
    { path: '/manager/areas/:workAreaId/tasks', component: () => import('../views/execution/AreaTasksView.vue'), meta: { roles: [roles.manager], title: '区域与区内计划' } },
    { path: '/field', redirect: '/field/ground' },
    { path: '/field/ground', component: () => import('../views/execution/WorkerHomeView.vue'), meta: { roles: [roles.worker], title: '地面调查执行记录', executionMethod: 'GROUND' } },
    { path: '/field/drone', component: () => import('../views/execution/WorkerHomeView.vue'), meta: { roles: [roles.worker], title: '无人机执行记录', executionMethod: 'DRONE' } },
    { path: '/field/tasks/:taskId', component: () => import('../views/execution/FieldExecutionView.vue'), meta: { roles: [roles.worker], title: '现场定位与采集' } },
    { path: '/field/tasks/:taskId/flights', component: () => import('../views/execution/FlightRecordsView.vue'), meta: { roles: [roles.worker], title: '无人机架次' } },
    { path: '/field/tasks/:taskId/submission', component: () => import('../views/execution/SubmissionView.vue'), meta: { roles: [roles.worker], title: '成果提交' } },
    { path: '/execution', redirect: '/manager' },
    { path: '/execution/tasks/:taskId/plan', redirect: to => `/manager/tasks/${to.params.taskId}/plan` },
    { path: '/execution/tasks/:taskId/field', redirect: to => `/field/tasks/${to.params.taskId}` },
    { path: '/execution/tasks/:taskId/flights', redirect: to => `/field/tasks/${to.params.taskId}/flights` },
    { path: '/execution/tasks/:taskId/submission', redirect: to => `/field/tasks/${to.params.taskId}/submission` },
    { path: '/execution/:pathMatch(.*)*', redirect: '/records' },
    { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue') }
  ]
})

router.beforeEach(to => {
  const role = workflowRole.value
  if (to.path === '/login') return role ? homeForRole(role) : true
  if (!role) return { path: '/login', query: { redirect: to.fullPath } }
  const allowed = to.meta.roles
  if (allowed && !allowed.includes(role)) return homeForRole(role)
  return true
})

export default router
