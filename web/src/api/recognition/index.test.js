import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { uploadFile } from './files.js'
import { batchDeleteSamples, listSamples } from './samples.js'
import { submitObservation } from './observations.js'

function response(data) {
  return Promise.resolve(new Response(JSON.stringify({ code: 'OK', message: 'success', data }), {
    status: 200,
    headers: { 'content-type': 'application/json' }
  }))
}

describe('recognition API', () => {
  beforeEach(() => {
    vi.stubGlobal('fetch', vi.fn())
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('uploads a file as multipart without manually setting the boundary', async () => {
    fetch.mockReturnValue(response({ fileId: '501' }))
    const file = new File([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], 'tree.png', { type: 'image/png' })

    await uploadFile(file)

    const options = fetch.mock.calls[0][1]
    expect(options.method).toBe('POST')
    expect(options.body).toBeInstanceOf(FormData)
    expect(options.headers?.['Content-Type']).toBeUndefined()
  })

  it('keeps string identifiers and query parameters', async () => {
    fetch.mockReturnValue(response({ items: [], total: 0, page: 2, pageSize: 20 }))

    await listSamples({ speciesId: '9007199254740993', page: 2, pageSize: 20 })

    expect(fetch.mock.calls[0][0]).toContain('speciesId=9007199254740993')
    expect(fetch.mock.calls[0][0]).toContain('page=2')
  })

  it('sends a string ID array when deleting samples in bulk', async () => {
    fetch.mockReturnValue(response({ successCount: 1, failures: [] }))

    await batchDeleteSamples(['9007199254740993'])

    const options = fetch.mock.calls[0][1]
    expect(JSON.parse(options.body)).toEqual({ ids: ['9007199254740993'] })
    expect(options.headers['Content-Type']).toBe('application/json')
  })

  it('uses the dedicated submit action for observations', async () => {
    fetch.mockReturnValue(response({ observationId: '301', status: 'SUBMITTED' }))

    await submitObservation('301')

    expect(fetch.mock.calls[0][0]).toBe('/api/recognition/observations/301/submit')
    expect(fetch.mock.calls[0][1].method).toBe('POST')
  })
})
