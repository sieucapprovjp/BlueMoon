// Token storage decision (docs/architecture/frontend.md): the 30-minute access
// token lives only in memory; the rotating refresh token is kept in
// localStorage so a trusted device stays signed in for the 30-day sliding
// session (ADR-012). Nothing else about the session is persisted.
const REFRESH_KEY = 'bluemoon.refreshToken'

let accessToken: string | null = null

export const tokenStore = {
  getAccessToken: () => accessToken,
  getRefreshToken: () => window.localStorage.getItem(REFRESH_KEY),
  set(pair: { accessToken: string; refreshToken: string }) {
    accessToken = pair.accessToken
    window.localStorage.setItem(REFRESH_KEY, pair.refreshToken)
  },
  clear() {
    accessToken = null
    window.localStorage.removeItem(REFRESH_KEY)
  },
}
