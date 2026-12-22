import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, describeError, request } from './client'

function mockFetch(response: Response) {
  const fetchMock = vi.fn().mockResolvedValue(response)
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

describe('request', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('sends the CSRF header and parses JSON', async () => {
    const fetchMock = mockFetch(new Response(JSON.stringify({ id: 1 }), { status: 200 }))

    await expect(request('GET', '/api/admin/topics')).resolves.toEqual({ id: 1 })
    expect(fetchMock).toHaveBeenCalledWith('/api/admin/topics', {
      method: 'GET',
      headers: { Accept: 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
      body: undefined,
    })
  })

  it('sends JSON bodies with a JSON content type', async () => {
    const fetchMock = mockFetch(new Response(JSON.stringify({ id: 2 }), { status: 201 }))

    await request('POST', '/api/admin/topics', { name: 'Java' })

    const [, init] = fetchMock.mock.calls[0]
    expect(init.headers['Content-Type']).toBe('application/json')
    expect(init.body).toBe('{"name":"Java"}')
  })

  it('returns undefined for 204', async () => {
    mockFetch(new Response(null, { status: 204 }))

    await expect(request('DELETE', '/api/admin/topics/1')).resolves.toBeUndefined()
  })

  it('turns problem details into ApiError with field errors', async () => {
    mockFetch(
      new Response(
        JSON.stringify({ status: 400, detail: 'Validation failed', errors: [{ field: 'name', message: 'must not be blank' }] }),
        { status: 400 },
      ),
    )

    const error = await request('POST', '/x', {}).catch((e: unknown) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).status).toBe(400)
    expect(describeError(error)).toBe('name: must not be blank')
  })

  it('falls back to the status when the body is not JSON', async () => {
    mockFetch(new Response('<html>bad gateway</html>', { status: 502 }))

    const error = await request('GET', '/x').catch((e: unknown) => e)
    expect(describeError(error)).toBe('Request failed with status 502')
  })
})
