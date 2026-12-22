import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, fetchPing } from './client'

describe('fetchPing', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('sends admin headers and returns the parsed body', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ status: 'ok' }), { status: 200 }),
    )
    vi.stubGlobal('fetch', fetchMock)

    await expect(fetchPing()).resolves.toEqual({ status: 'ok' })
    expect(fetchMock).toHaveBeenCalledWith('/api/admin/ping', {
      headers: { Accept: 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
    })
  })

  it('throws ApiError with the status on failure', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('', { status: 502 })))

    await expect(fetchPing()).rejects.toMatchObject({ name: 'ApiError', status: 502 })
    await expect(fetchPing()).rejects.toBeInstanceOf(ApiError)
  })
})
