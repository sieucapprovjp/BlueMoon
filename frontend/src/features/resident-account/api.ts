import type {
  ResidentInvitationResult,
  ResidentCharges,
  ResidentPortal,
  ResidentAccountStatus,
  TokenPair,
} from './types'
import { residentApiClient } from './residentApiClient'
import { apiClient } from '@/lib/api/client'

export async function residentLogin(email: string, password: string): Promise<TokenPair> {
  const { data } = await residentApiClient.post<TokenPair>('/api/v1/resident/auth', {
    email,
    password,
  })
  return data
}

export async function refreshResidentSession(refreshToken: string): Promise<TokenPair> {
  const { data } = await residentApiClient.post<TokenPair>('/api/v1/resident/auth/refresh', {
    refreshToken,
  })
  return data
}

export async function residentLogout(): Promise<void> {
  await residentApiClient.post('/api/v1/resident/auth/logout')
}

export async function getResidentPortal(): Promise<ResidentPortal> {
  const { data } = await residentApiClient.get<ResidentPortal>('/api/v1/resident/portal')
  return data
}

export async function getResidentCharges(): Promise<ResidentCharges> {
  const { data } = await residentApiClient.get<ResidentCharges>('/api/v1/resident/charges')
  return data
}

export async function activateResidentAccount(
  accountId: string,
  token: string,
  newPassword: string,
): Promise<void> {
  await residentApiClient.post(`/api/v1/resident/accounts/${accountId}/activate`, {
    token,
    newPassword,
  })
}

export async function getHouseholdResidentAccount(
  householdId: string,
): Promise<ResidentAccountStatus> {
  const { data } = await apiClient.get<ResidentAccountStatus>(
    `/api/v1/households/${householdId}/resident-account`,
  )
  return data
}

export async function inviteHouseholdRepresentative(
  householdId: string,
): Promise<ResidentInvitationResult> {
  const { data } = await apiClient.post<ResidentInvitationResult>(
    `/api/v1/households/${householdId}/resident-account/invitation`,
  )
  return data
}
