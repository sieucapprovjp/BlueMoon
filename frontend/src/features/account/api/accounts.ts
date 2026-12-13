import { apiClient } from '@/lib/api/client'
import type { Account } from '@/features/auth/types/auth'
import type { AccountListResponse, IssuedAccount, StaffAccountRequest } from '../types'

const BASE = '/api/v1/accounts'

export async function listAccounts(page: number, size: number): Promise<AccountListResponse> {
  const { data } = await apiClient.get<AccountListResponse>(BASE, { params: { page, size } })
  return data
}

export async function issueStaffAccount(body: StaffAccountRequest): Promise<IssuedAccount> {
  const { data } = await apiClient.post<IssuedAccount>(BASE, body)
  return data
}

export async function sendReplacementActivationLink(id: string): Promise<IssuedAccount> {
  const { data } = await apiClient.post<IssuedAccount>(
    `${BASE}/${id}/send-replacement-activation-link`,
  )
  return data
}

export async function disableStaffAccount(id: string, reason: string): Promise<Account> {
  const { data } = await apiClient.post<Account>(`${BASE}/${id}/disable`, { reason })
  return data
}

export async function restoreStaffAccount(id: string, reason: string): Promise<Account> {
  const { data } = await apiClient.post<Account>(`${BASE}/${id}/restore`, { reason })
  return data
}
