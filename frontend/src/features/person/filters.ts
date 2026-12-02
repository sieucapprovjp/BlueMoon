import type { PersonListQuery, PersonStatusFilter } from './types/person'

export interface PersonFilters {
  q: string
  nationalId: string
  email: string
  phone: string
  status: PersonStatusFilter
}

export const EMPTY_FILTERS: PersonFilters = {
  q: '',
  nationalId: '',
  email: '',
  phone: '',
  status: 'ALL',
}

export function hasActiveFilters(filters: PersonFilters): boolean {
  return (
    filters.q.trim() !== '' ||
    filters.nationalId.trim() !== '' ||
    filters.email.trim() !== '' ||
    filters.phone.trim() !== '' ||
    filters.status !== 'ALL'
  )
}

/** Client-side usability check; the backend stays authoritative. */
export function validateFilters(filters: PersonFilters): string | null {
  void filters
  // No cross-field validation rules for person filters.
  return null
}

export function toListQuery(filters: PersonFilters, page: number, size: number): PersonListQuery {
  const query: PersonListQuery = { page, size }

  const q = filters.q.trim()
  if (q) query.q = q

  const nationalId = filters.nationalId.trim()
  if (nationalId) query.nationalId = nationalId

  const email = filters.email.trim()
  if (email) query.email = email

  const phone = filters.phone.trim()
  if (phone) query.phone = phone

  if (filters.status !== 'ALL') query.status = filters.status

  return query
}
