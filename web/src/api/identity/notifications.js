import { request } from '../http.js'

const query = params => {
  const search = new URLSearchParams()
  Object.entries(params || {}).forEach(([key, value]) => {
    if (value !== '' && value != null) search.set(key, String(value))
  })
  const text = search.toString()
  return text ? '?' + text : ''
}

export const listNotifications = (params = {}) => request('/api/identity/notifications' + query(params))
export const readNotification = (id) => request(`/api/identity/notifications/${id}/read`, { method: 'POST' })
export const readAllNotifications = () => request('/api/identity/notifications/read-all', { method: 'POST' })
