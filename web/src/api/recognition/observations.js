import { request } from '../http.js'

function queryString(params = {}) {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== '' && value !== null && value !== undefined) query.set(key, String(value))
  })
  const text = query.toString()
  return text ? `?${text}` : ''
}

function nullable(value) {
  return value === '' || value === undefined ? null : value
}

function payload(source) {
  return {
    ...source,
    speciesId: nullable(source.speciesId),
    workAreaId: nullable(source.workAreaId),
    executionId: nullable(source.executionId),
    siteId: nullable(source.siteId),
    flightId: nullable(source.flightId),
    identifyTaskId: nullable(source.identifyTaskId),
    longitude: nullable(source.longitude),
    latitude: nullable(source.latitude),
    sampleIds: (source.sampleIds || []).map(String)
  }
}

export function listObservations(params) {
  return request(`/api/recognition/observations${queryString(params)}`)
}

export function getObservation(observationId) {
  return request(`/api/recognition/observations/${encodeURIComponent(observationId)}`)
}

export function createObservation(data) {
  return request('/api/recognition/observations', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload(data))
  })
}

export function updateObservation(observationId, data) {
  return request(`/api/recognition/observations/${encodeURIComponent(observationId)}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload(data))
  })
}

export function submitObservation(observationId) {
  return request(`/api/recognition/observations/${encodeURIComponent(observationId)}/submit`, {
    method: 'POST'
  })
}

export function deleteObservation(observationId) {
  return request(`/api/recognition/observations/${encodeURIComponent(observationId)}`, {
    method: 'DELETE'
  })
}

export function batchDeleteObservations(ids) {
  return request('/api/recognition/observations/batch-delete', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ ids })
  })
}
