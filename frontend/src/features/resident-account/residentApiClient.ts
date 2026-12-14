import axios, { type AxiosError, type AxiosInstance, type InternalAxiosRequestConfig } from 'axios'
import type { TokenPair } from './types'
import { residentTokenStore } from './residentTokenStore'

export const residentApiClient: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_ORIGIN,
})

const PUBLIC_PATHS = ['/api/v1/resident/auth', '/api/v1/resident/auth/refresh']
const PUBLIC_ACTIVATION = /^\/api\/v1\/resident\/accounts\/[^/]+\/activate$/

function isPublic(url: string | undefined) {
  if (!url) return false
  const path = url.split('?')[0] ?? url
  return PUBLIC_PATHS.includes(path) || PUBLIC_ACTIVATION.test(path)
}

async function refreshTokens(refreshToken: string): Promise<TokenPair> {
  const { data } = await residentApiClient.post<TokenPair>('/api/v1/resident/auth/refresh', {
    refreshToken,
  })
  return data
}

let refreshing: Promise<boolean> | null = null

function renewSession(): Promise<boolean> {
  const refreshToken = residentTokenStore.getRefreshToken()
  if (!refreshToken) return Promise.resolve(false)
  refreshing ??= refreshTokens(refreshToken)
    .then((pair) => {
      residentTokenStore.set(pair)
      return true
    })
    .catch(() => {
      residentTokenStore.clear()
      return false
    })
    .finally(() => {
      refreshing = null
    })
  return refreshing
}

type RetriableConfig = InternalAxiosRequestConfig & { _retried?: boolean }

export const residentSessionEvents = new EventTarget()

residentApiClient.interceptors.request.use((config) => {
  const token = residentTokenStore.getAccessToken()
  if (token && !isPublic(config.url)) config.headers.set('Authorization', `Bearer ${token}`)
  return config
})

residentApiClient.interceptors.response.use(undefined, async (error: AxiosError) => {
  const config = error.config as RetriableConfig | undefined
  if (error.response?.status !== 401 || !config || config._retried || isPublic(config.url)) {
    throw error
  }
  config._retried = true
  if (await renewSession()) {
    config.headers.set('Authorization', `Bearer ${residentTokenStore.getAccessToken()}`)
    return residentApiClient.request(config)
  }
  residentSessionEvents.dispatchEvent(new Event('expired'))
  throw error
})

export function renewResidentSession() {
  return renewSession()
}
