import { createRouter, createWebHistory } from 'vue-router'
import { authState, restoreSession } from '../state/auth.js'
import { hasAnyRole } from '../config/navigation.js'

const recognitionView = () => import('../views/recognition/IndexView.vue')
const fieldworkView = () => import('../views/fieldwork/FieldworkView.vue')

const fieldworkResources = ['organizations', 'projects', 'work-areas', 'subareas', 'tasks']
const fieldworkRoutes = fieldworkResources.flatMap(resource => [
  { path: `/fieldwork/${resource}`, component: fieldworkView, meta: { auth: true, resource, action: 'list' } },
  { path: `/fieldwork/${resource}/new`, component: fieldworkView, meta: { auth: true, resource, action: 'create' } },
  { path: `/fieldwork/${resource}/:id`, component: fieldworkView, meta: { auth: true, resource, action: 'detail' } },
  { path: `/fieldwork/${resource}/:id/edit`, component: fieldworkView, meta: { auth: true, resource, action: 'edit' } }
])

const recognitionRoutes = [
  { path: '/recognition/samples', component: () => import('../views/recognition/SamplesListView.vue'), meta: { auth: true } },
  { path: '/recognition/samples/new', component: () => import('../views/recognition/SampleFormView.vue'), meta: { auth: true } },
  { path: '/recognition/samples/:sampleId', component: () => import('../views/recognition/SampleDetailView.vue'), meta: { auth: true } },
  { path: '/recognition/samples/:sampleId/edit', component: () => import('../views/recognition/SampleFormView.vue'), meta: { auth: true } },
  { path: '/recognition/observations', component: () => import('../views/recognition/ObservationsListView.vue'), meta: { auth: true } },
  { path: '/recognition/observations/new', component: () => import('../views/recognition/ObservationFormView.vue'), meta: { auth: true } },
  { path: '/recognition/observations/:observationId', component: () => import('../views/recognition/ObservationDetailView.vue'), meta: { auth: true } },
  { path: '/recognition/observations/:observationId/edit', component: () => import('../views/recognition/ObservationFormView.vue'), meta: { auth: true } }
]

/** 社区：帖子列表与详情允许游客浏览，其余管理页需要登录。 */
const communityRoutes = [
  ['posts', 'PostsListView', false], ['posts/new', 'PostsFormView', true], ['posts/:postId', 'PostsDetailView', false],
  ['posts/:postId/edit', 'PostsEditView', true], ['reports', 'ReportsListView', true], ['reports/:reportId', 'ReportsDetailView', true],
  ['content-reviews', 'ContentReviewsListView', true], ['content-reviews/:reviewId', 'ContentReviewsDetailView', true],
  ['expert-apply', 'ExpertApplyView', true], ['expert-applications', 'ExpertApplicationsListView', true],
  ['expert-applications/:applicationId', 'ExpertApplicationsDetailView', true], ['experts', 'ExpertsListView', false],
  ['experts/:expertId', 'ExpertsDetailView', false], ['expert-questions', 'ExpertQuestionsListView', false],
  ['expert-questions/new', 'ExpertQuestionsFormView', true], ['expert-questions/:questionId', 'ExpertQuestionsDetailView', false],
  ['verifications', 'VerificationsListView', true], ['verifications/:verificationId', 'VerificationsDetailView', true]
].map(([path, view, auth]) => ({
  path: `/community/${path}`,
  component: () => import(`../views/community/${view}.vue`),
  meta: auth ? { auth: true } : {}
}))

/** 知识：图鉴、分类树、科普、问答对游客开放；收藏、会话、后台编辑需要登录。 */
const knowledgeChildren = [
  { path: '', component: () => import('../views/knowledge/KnowledgeHome.vue') },
  { path: 'taxa', component: () => import('../views/knowledge/TaxonPanel.vue') },
  { path: 'species', component: () => import('../views/knowledge/SpeciesList.vue') },
  { path: 'species/new', component: () => import('../views/knowledge/SpeciesEditor.vue'), meta: { auth: true } },
  { path: 'species/:id', component: () => import('../views/knowledge/SpeciesDetail.vue') },
  { path: 'species/:id/edit', component: () => import('../views/knowledge/SpeciesEditor.vue'), meta: { auth: true } },
  { path: 'species/:id/graph', component: () => import('../views/knowledge/GraphPanel.vue') },
  { path: 'articles', component: () => import('../views/knowledge/ArticleList.vue') },
  { path: 'articles/new', component: () => import('../views/knowledge/ArticleEditor.vue'), meta: { auth: true } },
  { path: 'articles/:id', component: () => import('../views/knowledge/ArticleDetail.vue') },
  { path: 'articles/:id/edit', component: () => import('../views/knowledge/ArticleEditor.vue'), meta: { auth: true } },
  { path: 'favorites', component: () => import('../views/knowledge/FavoriteList.vue'), meta: { auth: true } },
  { path: 'relations', component: () => import('../views/knowledge/RelationPanel.vue') },
  { path: 'entities', component: () => import('../views/knowledge/EntityPanel.vue'), meta: { auth: true } },
  // 专家问答统一由社区模块承接，知识模块只保留跳转，避免两套入口。
  { path: 'expert-questions', redirect: '/community/expert-questions' },
  { path: 'chat', component: () => import('../views/knowledge/ChatList.vue'), meta: { auth: true } },
  { path: 'chat/:id', component: () => import('../views/knowledge/ChatRoom.vue'), meta: { auth: true } }
]

const workbenchChildren = [
  { path: '', component: () => import('../views/workbench/WorkbenchHome.vue') },
  { path: 'overview', component: () => import('../views/workbench/OverviewView.vue'), meta: { roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN'] } },
  { path: 'accounts', component: () => import('../views/workbench/AccountsView.vue'), meta: { roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER'] } },
  { path: 'knowledge', component: () => import('../views/workbench/KnowledgeAdminView.vue'), meta: { roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN'] } },
  { path: 'experts', component: () => import('../views/workbench/ExpertsView.vue'), meta: { roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'EXPERT'] } },
  { path: 'tasks', component: () => import('../views/workbench/TasksView.vue'), meta: { roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER', 'FIELD_WORKER'] } },
  { path: 'task-overview', component: () => import('../views/workbench/TaskExecutionOverviewView.vue'), meta: { roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER'] } },
  { path: 'reviews', component: () => import('../views/workbench/ReviewsView.vue'), meta: { roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN'] } },
  { path: 'logs', component: () => import('../views/workbench/LogsView.vue'), meta: { roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN'] } }
]

const router = createRouter({
  history: createWebHistory(),
  // 前进/后退时恢复原来的滚动位置；列表数据是异步加载的，稍等一拍再滚动。
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) {
      return new Promise(resolve => setTimeout(() => resolve(savedPosition), 150))
    }
    return { top: 0 }
  },
  routes: [
    { path: '/', component: () => import('../views/home/HomeView.vue'), meta: { public: true } },
    { path: '/login', component: () => import('../views/identity/LoginView.vue'), meta: { public: true } },
    { path: '/register', component: () => import('../views/identity/RegisterView.vue'), meta: { public: true } },
    { path: '/forgot-password', component: () => import('../views/identity/ForgotPasswordView.vue'), meta: { public: true } },
    { path: '/forbidden', component: () => import('../views/ForbiddenView.vue'), meta: { public: true } },

    { path: '/zhitu', component: recognitionView, meta: { public: true, mode: 'image' } },
    { path: '/zhiyin', component: recognitionView, meta: { public: true, mode: 'audio' } },
    { path: '/recognition', redirect: '/zhitu' },

    { path: '/knowledge', component: () => import('../views/knowledge/KnowledgeView.vue'), meta: { public: true }, children: knowledgeChildren },
    { path: '/zhidao', redirect: '/knowledge/chat' },

    { path: '/community', component: () => import('../views/community/IndexView.vue'), meta: { public: true } },
    ...communityRoutes,
    { path: '/expert-questions', redirect: '/community/expert-questions' },

    { path: '/fieldwork', component: fieldworkView, meta: { public: true } },
    ...fieldworkRoutes,
    { path: '/fieldwork/organizations/:organizationId/members', component: fieldworkView, meta: { auth: true, resource: 'members', action: 'list' } },
    { path: '/fieldwork/work-areas/:id/map', component: fieldworkView, meta: { auth: true, resource: 'work-areas', action: 'map' } },

    ...recognitionRoutes,

    { path: '/execution/tasks/:taskId/plan', component: () => import('../views/execution/TaskPlanView.vue'), meta: { auth: true, roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER'] } },
    { path: '/execution/tasks/:taskId/flights', component: () => import('../views/execution/FlightRecordsView.vue'), meta: { auth: true, roles: ['FIELD_WORKER'] } },
    { path: '/execution/tasks/:taskId/field', component: () => import('../views/execution/FieldExecutionView.vue'), meta: { auth: true, roles: ['FIELD_WORKER'] } },
    { path: '/execution/tasks/:taskId/submission', component: () => import('../views/execution/SubmissionView.vue'), meta: { auth: true, roles: ['FIELD_WORKER'] } },
    { path: '/execution/tasks/:taskId/acceptance', component: () => import('../views/execution/AcceptanceView.vue'), meta: { auth: true, roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER'] } },
    // 计划与执行入口已并入工作台的任务页，保留旧的根路径跳转。
    { path: '/execution', redirect: '/workbench/tasks' },

    { path: '/profile', component: () => import('../views/account/ProfileView.vue'), meta: { auth: true } },
    { path: '/my-records', component: () => import('../views/account/MyRecordsView.vue'), meta: { auth: true } },
    { path: '/my-posts', component: () => import('../views/account/MyPostsView.vue'), meta: { auth: true } },
    { path: '/notifications', component: () => import('../views/account/NotificationsView.vue'), meta: { auth: true } },

    {
      path: '/workbench',
      component: () => import('../views/workbench/WorkbenchLayout.vue'),
      meta: { auth: true },
      children: workbenchChildren
    },

    { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue'), meta: { public: true } }
  ]
})

router.beforeEach(async to => {
  await restoreSession()

  const needsAuth = to.matched.some(record => record.meta.auth === true)
  const isEntryPage = to.path === '/login' || to.path === '/register'

  if (!authState.user && needsAuth) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (authState.user && isEntryPage) return '/'

  const requiredRoles = to.matched.flatMap(record => record.meta.roles ?? [])
  if (requiredRoles.length && !hasAnyRole(authState.user, requiredRoles)) {
    return '/forbidden'
  }
  return true
})

export default router
