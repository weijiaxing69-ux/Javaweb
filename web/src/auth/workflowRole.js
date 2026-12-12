import { ref } from 'vue'

const STORAGE_KEY = 'senzhi-workflow-role'
export const workflowRole = ref(typeof sessionStorage === 'undefined' ? null : sessionStorage.getItem(STORAGE_KEY))

export const roles = {
  manager: 'ORG_MANAGER',
  worker: 'FIELD_WORKER',
  admin: 'SYSTEM_ADMIN'
}

const IDENTITY_STORAGE_KEY = 'senzhi-workflow-identity'
export const workflowIdentity = ref(typeof sessionStorage === 'undefined' ? '' : sessionStorage.getItem(IDENTITY_STORAGE_KEY) || '')

function identityForRole(role) {
  if (role === roles.admin) return 'member6-sample-admin'
  if (role === roles.worker) return 'member6-field-worker'
  return 'member6-demo'
}

if (!workflowIdentity.value && workflowRole.value) {
  workflowIdentity.value = identityForRole(workflowRole.value)
  if (typeof sessionStorage !== 'undefined') sessionStorage.setItem(IDENTITY_STORAGE_KEY, workflowIdentity.value)
}

export function setWorkflowRole(role, identity = identityForRole(role)) {
  if (!Object.values(roles).includes(role)) throw new Error('未知工作角色')
  workflowRole.value = role
  workflowIdentity.value = identity
  sessionStorage.setItem(STORAGE_KEY, role)
  sessionStorage.setItem(IDENTITY_STORAGE_KEY, identity)
}

export function clearWorkflowRole() {
  workflowRole.value = null
  workflowIdentity.value = ''
  sessionStorage.removeItem(STORAGE_KEY)
  sessionStorage.removeItem(IDENTITY_STORAGE_KEY)
  sessionStorage.removeItem('senzhi-user-id')
  if (typeof localStorage !== 'undefined') localStorage.removeItem('senzhi.csrfToken')
}

export function homeForRole(role = workflowRole.value) {
  if (role === roles.manager) return '/manager/ground'
  if (role === roles.worker) return '/field/ground'
  if (role === roles.admin) return '/manager/overview'
  return '/login'
}
