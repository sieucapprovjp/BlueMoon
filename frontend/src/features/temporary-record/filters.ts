import type { TemporaryRecordListQuery, TemporaryRecordStatusFilter } from './types/temporaryRecord'

export interface TemporaryRecordFilters {
  personId: string
  householdId: string
  status: TemporaryRecordStatusFilter
  dateFrom: string
  dateTo: string
}

export const EMPTY_FILTERS: TemporaryRecordFilters = {
  personId: '',
  householdId: '',
  status: 'ALL',
  dateFrom: '',
  dateTo: '',
}

export function hasActiveFilters(filters: TemporaryRecordFilters): boolean {
  return (
    filters.personId !== '' ||
    filters.householdId.trim() !== '' ||
    filters.status !== 'ALL' ||
    filters.dateFrom !== '' ||
    filters.dateTo !== ''
  )
}

export const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

export interface TemporaryRecordFilterErrors {
  householdId?: string
  dateTo?: string
}

/** Client-side usability check; the backend stays authoritative. */
export function validateFilters(filters: TemporaryRecordFilters): TemporaryRecordFilterErrors {
  const errors: TemporaryRecordFilterErrors = {}
  const householdId = filters.householdId.trim()
  if (householdId && !UUID_PATTERN.test(householdId)) {
    errors.householdId = 'Mã hộ phải là UUID hợp lệ.'
  }
  if (filters.dateFrom && filters.dateTo && filters.dateFrom >= filters.dateTo) {
    errors.dateTo = 'Ngày kết thúc lọc phải sau ngày bắt đầu lọc.'
  }
  return errors
}

export function toListQuery(
  filters: TemporaryRecordFilters,
  page: number,
  size: number,
): TemporaryRecordListQuery {
  const query: TemporaryRecordListQuery = { page, size }

  if (filters.personId) query.personId = filters.personId
  const householdId = filters.householdId.trim()
  if (householdId) query.householdId = householdId
  if (filters.status !== 'ALL') query.status = filters.status
  if (filters.dateFrom) query.dateFrom = filters.dateFrom
  if (filters.dateTo) query.dateTo = filters.dateTo

  return query
}
