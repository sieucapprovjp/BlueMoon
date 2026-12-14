import type { TokenPair } from './types'

const REFRESH_KEY = 'bluemoon.resident.refreshToken'
let accessToken: string | null = null

export const residentTokenStore = {
  getAccessToken: () => accessToken,
  getRefreshToken: () => window.localStorage.getItem(REFRESH_KEY),
  set(pair: TokenPair) {
    accessToken = pair.accessToken
    window.localStorage.setItem(REFRESH_KEY, pair.refreshToken)
  },
  clear() {
    accessToken = null
    window.localStorage.removeItem(REFRESH_KEY)
  },
}
