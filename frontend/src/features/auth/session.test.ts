import axios, { type AxiosAdapter, type AxiosResponse } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { installAuthInterceptors, sessionEvents } from './session'
import { tokenStore } from './tokenStore'

vi.mock('./api/auth', () => ({ refreshTokens: vi.fn() }))
import { refreshTokens } from './api/auth'

function respond(config: { url?: string }, status: number, data: unknown = {}): AxiosResponse {
  return { data, status, statusText: '', headers: {}, config: config as never }
}

function clientWith(adapter: AxiosAdapter) {
  const client = axios.create({ adapter })
  installAuthInterceptors(client)
  return client
}

describe('auth interceptors', () => {
  beforeEach(() => {
    tokenStore.clear()
    vi.mocked(refreshTokens).mockReset()
  })

  it('attaches the bearer token except on public auth endpoints', async () => {
    tokenStore.set({ accessToken: 'access-1', refreshToken: 'refresh-1' })
    const seen: Record<string, unknown> = {}
    const client = clientWith((config) => {
      seen[config.url ?? ''] = config.headers.get('Authorization')
      return Promise.resolve(respond(config, 200))
    })
    await client.get('/api/v1/people')
    await client.post('/api/v1/auth', {})
    expect(seen['/api/v1/people']).toBe('Bearer access-1')
    expect(seen['/api/v1/auth']).toBeFalsy()
  })

  it('refreshes once on 401 and retries the request with the new token', async () => {
    tokenStore.set({ accessToken: 'old', refreshToken: 'refresh-1' })
    vi.mocked(refreshTokens).mockResolvedValue({
      accessToken: 'new',
      refreshToken: 'refresh-2',
      accessTokenExpiresAt: '',
      refreshTokenExpiresAt: '',
    })
    let calls = 0
    const client = clientWith((config) => {
      calls += 1
      const token = String(config.headers.get('Authorization'))
      if (token === 'Bearer old') {
        return Promise.reject({ isAxiosError: true, config, response: respond(config, 401) })
      }
      return Promise.resolve(respond(config, 200, { ok: true }))
    })
    const response = await client.get('/api/v1/people')
    expect(response.data).toEqual({ ok: true })
    expect(calls).toBe(2)
    expect(tokenStore.getRefreshToken()).toBe('refresh-2')
  })

  it('clears the session and signals expiry when refresh fails', async () => {
    tokenStore.set({ accessToken: 'old', refreshToken: 'refresh-1' })
    vi.mocked(refreshTokens).mockRejectedValue(new Error('revoked'))
    const expired = vi.fn()
    sessionEvents.addEventListener('expired', expired)
    const client = clientWith((config) =>
      Promise.reject({ isAxiosError: true, config, response: respond(config, 401) }),
    )
    await expect(client.get('/api/v1/people')).rejects.toBeDefined()
    expect(tokenStore.getRefreshToken()).toBeNull()
    expect(expired).toHaveBeenCalledTimes(1)
    sessionEvents.removeEventListener('expired', expired)
  })
})
