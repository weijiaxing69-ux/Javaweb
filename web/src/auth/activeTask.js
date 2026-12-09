import { ref } from 'vue'

const STORAGE_KEY = 'senzhi-active-task'
const METHOD_STORAGE_KEY = 'senzhi-active-task-method'
export const activeTaskId = ref(typeof sessionStorage === 'undefined' ? '' : sessionStorage.getItem(STORAGE_KEY) || '')
export const activeTaskMethod = ref(typeof sessionStorage === 'undefined' ? '' : sessionStorage.getItem(METHOD_STORAGE_KEY) || '')

export function setActiveTaskId(taskId, method = '') {
  activeTaskId.value = taskId ? String(taskId) : ''
  activeTaskMethod.value = taskId ? String(method || activeTaskMethod.value || '') : ''
  if (activeTaskId.value) sessionStorage.setItem(STORAGE_KEY, activeTaskId.value)
  else {
    sessionStorage.removeItem(STORAGE_KEY)
    activeTaskMethod.value = ''
    sessionStorage.removeItem(METHOD_STORAGE_KEY)
  }
  if (activeTaskMethod.value) sessionStorage.setItem(METHOD_STORAGE_KEY, activeTaskMethod.value)
  else sessionStorage.removeItem(METHOD_STORAGE_KEY)
}
