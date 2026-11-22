// Types mirror the `Person*` schemas in contracts/openapi.yaml.
// Keep them in sync with the contract, not with backend internals.

import type { PageMetadata } from '@/lib/api/types'

export type PersonGender = 'MALE' | 'FEMALE' | 'OTHER'

/** `ALL` is a UI-only value; the API has no wildcard status. */
export type PersonStatusFilter = 'ACTIVE' | 'ARCHIVED' | 'ALL'

export interface Person {
  id: string
  fullName: string
  gender?: PersonGender | null
  phone?: string | null
  email?: string | null
  /** 12-digit national ID (Vietnamese: CCCD). */
  nationalId?: string | null
  /** Omitted by the API while the person is active (`nullable` in the contract). */
  archivedAt?: string | null
  createdAt: string
  updatedAt: string
}

export interface PersonRequest {
  fullName: string
  gender?: PersonGender | null
  phone?: string | null
  email?: string | null
  nationalId?: string | null
}

export interface PersonListResponse {
  items: Person[]
  page: PageMetadata
}

export interface PersonListQuery {
  page: number
  size: number
  sort?: string
  /** Accent/case-insensitive search on full name. */
  q?: string
  nationalId?: string
  email?: string
  phone?: string
  status?: 'ACTIVE' | 'ARCHIVED'
}
