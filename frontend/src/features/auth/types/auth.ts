// Mirrors LoginResponse, RefreshResponse and AccountResponse in contracts/openapi.yaml.
export interface TokenPair {
  accessToken: string
  refreshToken: string
  accessTokenExpiresAt: string
  refreshTokenExpiresAt: string
}

export type AccountRole = 'ACCOUNT_ADMIN' | 'STAFF'

export interface Account {
  id: string
  email: string
  fullName: string
  phone?: string
  role: AccountRole
  status: 'PENDING_ACTIVATION' | 'ACTIVE' | 'DISABLED'
  activatedAt?: string
  createdAt: string
  updatedAt: string
}
