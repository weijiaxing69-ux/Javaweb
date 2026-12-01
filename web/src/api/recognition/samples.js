import { request } from '../http.js'

function queryString(params = {}) {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== '' && value !== null && value !== undefined) query.set(key, String(value))
  })
  const text = query.toString()
  return text ? `?${text}` : ''
}

export function listSamples(params) {
  return request(`/api/recognition/samples${queryString(params)}`)
}

export function getSample(sampleId) {
  return request(`/api/recognition/samples/${encodeURIComponent(sampleId)}`)
}

export function createSample(payload) {
  return request('/api/recognition/samples', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  })
}

export function updateSample(sampleId, payload) {
  return request(`/api/recognition/samples/${encodeURIComponent(sampleId)}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  })
}

export function deleteSample(sampleId) {
  return request(`/api/recognition/samples/${encodeURIComponent(sampleId)}`, { method: 'DELETE' })
}

export function batchDeleteSamples(ids) {
  return request('/api/recognition/samples/batch-delete', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ ids })
  })
}
