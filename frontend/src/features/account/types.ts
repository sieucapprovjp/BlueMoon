import type { Account } from '@/features/auth/types/auth'

// Mirrors AccountListResponse and StaffAccountResponse in contracts/openapi.yaml.
export interface AccountListResponse {
  items: Account[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface IssuedAccount extends Account {
  /** Send outcome of the activation email (ADR-012); false means a replacement link is needed. */
  activationEmailSent: boolean
}

export interface StaffAccountRequest {
  email: string
  fullName: string
  phone?: string
}
