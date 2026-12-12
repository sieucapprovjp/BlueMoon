import type { AxiosError, AxiosInstance, InternalAxiosRequestConfig } from 'axios'
import { refreshTokens } from './api/auth'
import { tokenStore } from './tokenStore'

// Public auth endpoints never carry a bearer token and are never retried.
const PUBLIC_PATHS = ['/api/v1/auth', '/api/v1/auth/refresh']

function isPublicAuthUrl(url: string | undefined): boolean {
  if (!url) return false
  const path = url.split('?')[0] ?? url
  return PUBLIC_PATHS.includes(path) || /^\/api\/v1\/accounts\/[^/]+\/activate$/.test(path)
}

/** Fired when the session can no longer be renewed so the UI can return to the login page. */
export const sessionEvents = new EventTarget()

let refreshing: Promise<boolean> | null = null

/** Single-flight refresh: concurrent 401s share one rotation of the refresh token. */
export function renewSession(): Promise<boolean> {
  const refreshToken = tokenStore.getRefreshToken()
  if (!refreshToken) return Promise.resolve(false)
  refreshing ??= refreshTokens(refreshToken)
    .then((pair) => {
      tokenStore.set(pair)
      return true
    })
    .catch(() => {
      tokenStore.clear()
      return false
    })
    .finally(() => {
      refreshing = null
    })
  return refreshing
}

type RetriableConfig = InternalAxiosRequestConfig & { _retried?: boolean }

export function installAuthInterceptors(client: AxiosInstance): void {
  client.interceptors.request.use((config) => {
    const token = tokenStore.getAccessToken()
    if (token && !isPublicAuthUrl(config.url)) {
      config.headers.set('Authorization', `Bearer ${token}`)
    }
    return config
  })

  client.interceptors.response.use(undefined, async (error: AxiosError) => {
    const config = error.config as RetriableConfig | undefined
    if (
      error.response?.status !== 401 ||
      !config ||
      config._retried ||
      isPublicAuthUrl(config.url)
    ) {
      throw error
    }
    config._retried = true
    if (await renewSession()) {
      config.headers.set('Authorization', `Bearer ${tokenStore.getAccessToken()}`)
      return client.request(config)
    }
    sessionEvents.dispatchEvent(new Event('expired'))
    throw error
  })
}
