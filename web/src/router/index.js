import { createRouter, createWebHistory } from 'vue-router'

// 知识模块统一使用一个父页面 KnowledgeView，子路由在父页面内切换。
// 所有页面组件都使用动态 import，Vite 构建时会自动拆包，首屏只加载当前页。
const knowledgeView = () => import('../views/knowledge/KnowledgeView.vue')
const knowledgeRoutes = [
  {
    path: '/knowledge',
    component: knowledgeView,
    children: [
      // 路径为空表示 /knowledge 本身，显示模块概览。
      { path: '', component: () => import('../views/knowledge/KnowledgeHome.vue') },
      // 分类树、物种、文章、收藏、关系、节点、问答。
      { path: 'taxa', component: () => import('../views/knowledge/TaxonPanel.vue') },
      { path: 'species', component: () => import('../views/knowledge/SpeciesList.vue') },
      { path: 'species/new', component: () => import('../views/knowledge/SpeciesEditor.vue') },
      // 注意：/new 必须放在 /:id 之前，否则 new 会被当成 id。
      { path: 'species/:id', component: () => import('../views/knowledge/SpeciesDetail.vue') },
      { path: 'species/:id/edit', component: () => import('../views/knowledge/SpeciesEditor.vue') },
      { path: 'species/:id/graph', component: () => import('../views/knowledge/GraphPanel.vue') },
      { path: 'articles', component: () => import('../views/knowledge/ArticleList.vue') },
      { path: 'articles/new', component: () => import('../views/knowledge/ArticleEditor.vue') },
      { path: 'articles/:id', component: () => import('../views/knowledge/ArticleDetail.vue') },
      { path: 'articles/:id/edit', component: () => import('../views/knowledge/ArticleEditor.vue') },
      { path: 'favorites', component: () => import('../views/knowledge/FavoriteList.vue') },
      { path: 'relations', component: () => import('../views/knowledge/RelationPanel.vue') },
      { path: 'entities', component: () => import('../views/knowledge/EntityPanel.vue') },
      { path: 'expert-questions', component: () => import('../views/knowledge/ExpertQuestionPanel.vue') },
      { path: 'chat', component: () => import('../views/knowledge/ChatList.vue') },
      { path: 'chat/:id', component: () => import('../views/knowledge/ChatRoom.vue') }
    ]
  }
]

// createWebHistory 使用浏览器 history API，地址栏是 /knowledge/species 这样的真实路径。
// 生产环境需要服务器把未知路径回退到 index.html，否则刷新会 404。
export default createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: () => import('../views/home/HomeView.vue') },
    ...knowledgeRoutes,
    // 通配路由必须放最后，兜底未知地址。
    { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue') }
  ]
})
