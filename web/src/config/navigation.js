/**
 * 全站导航模型：主菜单、角色入口、用户下拉菜单、工作台侧边栏。
 * 页面和路由都从这里取值，避免各处各写一份。
 */

export const PUBLIC_NAV = [
  { key: 'home', label: '首页', to: '/' },
  { key: 'zhitu', label: '知图', to: '/zhitu' },
  { key: 'zhiyin', label: '知音', to: '/zhiyin' },
  { key: 'knowledge', label: '知识', to: '/knowledge' },
  { key: 'zhidao', label: '知道', to: '/zhidao' },
  { key: 'community', label: '社区交流', to: '/community' },
  { key: 'questions', label: '专家问答', to: '/expert-questions' },
  { key: 'fieldwork', label: '野外作业', to: '/fieldwork' }
]

export const ROLE_LABELS = {
  SUPER_ADMIN: '超级管理员',
  SYSTEM_ADMIN: '系统管理员',
  ORG_MANAGER: '单位管理者',
  FIELD_WORKER: '作业人员',
  EXPERT: '认证专家',
  REGISTERED_USER: '注册用户'
}

/** 工作台菜单：roles 为空表示无需额外角色（工作台本身已要求登录）。 */
export const WORKBENCH_MENU = [
  { key: 'overview', label: '系统概览', icon: '◱', to: '/workbench/overview', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN'] },
  { key: 'accounts', label: '账号与单位', icon: '☰', to: '/workbench/accounts', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER'] },
  { key: 'knowledge', label: '物种与知识', icon: '❧', to: '/workbench/knowledge', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN'] },
  { key: 'experts', label: '专家协作', icon: '✦', to: '/workbench/experts', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'EXPERT'] },
  {
    key: 'tasks', label: '任务', icon: '⌖', to: '/workbench/tasks', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER', 'FIELD_WORKER'],
    children: [
      { key: 'task-overview', label: '执行概览与导出', to: '/workbench/task-overview', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER'] },
      { key: 'ground-tasks', label: '地面调查', to: '/workbench/tasks?method=GROUND', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER', 'FIELD_WORKER'] },
      { key: 'drone-tasks', label: '无人机巡查', to: '/workbench/tasks?method=DRONE', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER', 'FIELD_WORKER'] }
    ]
  },
  { key: 'reviews', label: '内容审核', icon: '◈', to: '/workbench/reviews', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN'] },
  { key: 'logs', label: '统计与日志', icon: '⌸', to: '/workbench/logs', roles: ['SUPER_ADMIN', 'SYSTEM_ADMIN'] }
]

export const USER_MENU = [
  { key: 'profile', label: '个人信息', to: '/profile' },
  { key: 'password', label: '修改密码', to: '/profile?tab=password' },
  { key: 'favorites', label: '我的收藏', to: '/knowledge/favorites' },
  { key: 'records', label: '我的记录', to: '/my-records' },
  { key: 'posts', label: '我的帖子', to: '/my-posts' },
  { key: 'notifications', label: '通知中心', to: '/notifications' }
]

export function rolesOf(user) {
  return user?.roleCodes ?? []
}

export function hasRole(user, role) {
  return rolesOf(user).includes(role)
}

export function hasAnyRole(user, roles = []) {
  if (!roles.length) return true
  const owned = rolesOf(user)
  return roles.some(role => owned.includes(role))
}

export function isAdmin(user) {
  return hasAnyRole(user, ['SUPER_ADMIN', 'SYSTEM_ADMIN'])
}

export function displayRole(user) {
  const roles = rolesOf(user)
  for (const role of ['SUPER_ADMIN', 'SYSTEM_ADMIN', 'ORG_MANAGER', 'EXPERT', 'FIELD_WORKER']) {
    if (roles.includes(role)) return ROLE_LABELS[role]
  }
  return ROLE_LABELS.REGISTERED_USER
}

/**
 * 角色对应的工作台入口。一个账号可能有多个角色，按权限从高到低取第一个。
 * 作业人员不额外增加入口：主菜单里的“野外作业”对他们就是可操作的页面。
 */
export function workbenchEntry(user) {
  if (!user) return null
  if (hasAnyRole(user, ['SUPER_ADMIN', 'SYSTEM_ADMIN'])) {
    return { key: 'system', label: '系统管理工作台', to: '/workbench/overview' }
  }
  if (hasRole(user, 'ORG_MANAGER')) {
    return { key: 'org', label: '单位管理工作台', to: '/workbench/tasks' }
  }
  if (hasRole(user, 'EXPERT')) {
    return { key: 'expert', label: '专家工作台', to: '/workbench/experts' }
  }
  return null
}

export function workbenchMenu(user) {
  return WORKBENCH_MENU.filter(item => hasAnyRole(user, item.roles)).map(item => ({
    ...item,
    children: item.children?.filter(child => hasAnyRole(user, child.roles)) ?? []
  }))
}

export function defaultWorkbenchPath(user) {
  return workbenchEntry(user)?.to ?? '/workbench/tasks'
}
