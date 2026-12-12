import { request } from '../http.js'

const path = '/api/fieldwork'

export const listDemoManagerIdentities = () => request(`${path}/demo-manager-identities`)
export const getFieldworkContext = () => request(`${path}/context`)
export const listOrganizations = () => request(`${path}/organizations`)
export const listManagerCandidates = () => request(`${path}/organizations/manager-candidates`)
export const createOrganization = payload => request(`${path}/organizations`, json('POST', payload))
export const authorizeManager = (organizationId, managerId) => request(`${path}/organizations/${organizationId}/managers/${managerId}`, { method: 'POST' })
export const updateOrganizationStatus = (organizationId, status) => request(`${path}/organizations/${organizationId}/status`, json('PATCH', { status }))

export const listMembers = () => request(`${path}/members`)
export const listMemberCandidates = () => request(`${path}/members/candidates`)
export const addMember = userId => request(`${path}/members`, json('POST', { userId }))
export const updateMemberStatus = (userId, status) => request(`${path}/members/${userId}/status`, json('PATCH', { status }))
export const updateMemberStatuses = (userIds, status) => request(`${path}/members/bulk-status`, json('PATCH', { userIds, status }))

export const listProjects = () => request(`${path}/projects`)
export const getProjectOptions = () => request(`${path}/projects/options`)
export const saveProject = payload => request(`${path}/projects`, json('POST', payload))
export const archiveProject = projectId => request(`${path}/projects/${projectId}`, { method: 'DELETE' })

export const listWorkAreas = (page = 1, pageSize = 8, q = '') => request(`${path}/work-areas?page=${page}&pageSize=${pageSize}&q=${encodeURIComponent(q)}`)
export const getWorkAreaOptions = () => request(`${path}/work-areas/options`)
export const getWorkArea = workAreaId => request(`${path}/work-areas/${workAreaId}`)
export const getWorkAreaVersions = workAreaId => request(`${path}/work-areas/${workAreaId}/versions`)
export const saveWorkArea = payload => request(`${path}/work-areas`, json('POST', payload))
export const updateWorkAreaStatus = (workAreaId, status) => request(`${path}/work-areas/${workAreaId}/status`, json('PATCH', { status }))
export const updateWorkAreaStatuses = (workAreaIds, status) => request(`${path}/work-areas/bulk-status?status=${encodeURIComponent(status)}`, json('PATCH', { workAreaIds }))
export const deleteWorkAreas = workAreaIds => request(`${path}/work-areas`, json('DELETE', { workAreaIds }))

function json(method, body) {
  return { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}
