import { apiClient } from '@/lib/api/client'
import type { Account, TokenPair } from '../types/auth'

export async function login(email: string, password: string): Promise<TokenPair> {
  const { data } = await apiClient.post<TokenPair>('/api/v1/auth', { email, password })
  return data
}

export async function refreshTokens(refreshToken: string): Promise<TokenPair> {
  const { data } = await apiClient.post<TokenPair>('/api/v1/auth/refresh', { refreshToken })
  return data
}

export async function logout(): Promise<void> {
  await apiClient.post('/api/v1/auth/logout')
}

export async function getCurrentAccount(): Promise<Account> {
  const { data } = await apiClient.get<Account>('/api/v1/me')
  return data
}

export async function activateAccount(
  accountId: string,
  token: string,
  newPassword: string,
): Promise<Account> {
  const { data } = await apiClient.post<Account>(`/api/v1/accounts/${accountId}/activate`, {
    token,
    newPassword,
  })
  return data
}
