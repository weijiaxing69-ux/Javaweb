<script setup>
// 应用外壳只保留知识模块导航；具体页面由 RouterView 渲染。
// 左侧导航使用 RouterLink，点击时不会刷新整页，只切换前端路由。
</script>
<template>
  <header>
    <RouterLink class="brand" to="/">森知平台</RouterLink>
    <span>野生动植物识别与知识服务 · 成员2知识模块</span>
  </header>
  <div class="layout">
    <!-- 只有一个功能模块，所以导航保持最简，避免出现其他成员的空入口。 -->
    <nav aria-label="功能模块">
      <RouterLink to="/">工程首页</RouterLink>
      <RouterLink to="/knowledge">物种图鉴与知识服务</RouterLink>
    </nav>
    <!-- 子路由页面替换在这里；KnowledgeView 内部还有二级 RouterView。 -->
    <main><RouterView /></main>
  </div>
</template>
