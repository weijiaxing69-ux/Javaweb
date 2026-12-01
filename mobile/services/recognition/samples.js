import { request } from '../request.js'

function queryString(params = {}) {
  const query = []
  Object.entries(params).forEach(([key, value]) => {
    if (value !== '' && value !== null && value !== undefined) {
      query.push(`${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`)
    }
  })
  return query.length ? `?${query.join('&')}` : ''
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
    header: { 'Content-Type': 'application/json' },
    data: payload
  })
}

export function updateSample(sampleId, payload) {
  return request(`/api/recognition/samples/${encodeURIComponent(sampleId)}`, {
    method: 'PATCH',
    header: { 'Content-Type': 'application/json' },
    data: payload
  })
}

export function deleteSample(sampleId) {
  return request(`/api/recognition/samples/${encodeURIComponent(sampleId)}`, { method: 'DELETE' })
}

export function batchDeleteSamples(ids) {
  return request('/api/recognition/samples/batch-delete', {
    method: 'POST',
    header: { 'Content-Type': 'application/json' },
    data: { ids }
  })
}
