import type { ApartmentListQuery, ApartmentStatus } from './types/apartment'
import { isUuid } from './relationships'

/** `ALL` is a UI-only value; the API has no wildcard status. */
export type ApartmentStatusFilter = ApartmentStatus | 'ALL'

export interface ApartmentFilters {
  code: string
  status: ApartmentStatusFilter
  floor?: number
  minArea?: number
  maxArea?: number
  ownerId?: string
  householdId?: string
}

export const EMPTY_FILTERS: ApartmentFilters = {
  code: '',
  status: 'ALL',
}

export function hasActiveFilters(filters: ApartmentFilters): boolean {
  return (
    filters.code.trim() !== '' ||
    filters.floor !== undefined ||
    filters.status !== 'ALL' ||
    filters.minArea !== undefined ||
    filters.maxArea !== undefined ||
    Boolean(filters.ownerId?.trim()) ||
    Boolean(filters.householdId?.trim())
  )
}

/** Client-side usability check; the backend stays authoritative. */
export function validateFilters(filters: ApartmentFilters): string | null {
  if (
    filters.minArea !== undefined &&
    filters.maxArea !== undefined &&
    filters.minArea > filters.maxArea
  ) {
    return 'Diện tích tối thiểu không được lớn hơn diện tích tối đa.'
  }
  if (filters.ownerId?.trim() && !isUuid(filters.ownerId)) {
    return 'Mã chủ sở hữu phải là UUID hợp lệ.'
  }
  if (filters.householdId?.trim() && !isUuid(filters.householdId)) {
    return 'Mã hộ gia đình phải là UUID hợp lệ.'
  }
  return null
}

export function toListQuery(
  filters: ApartmentFilters,
  page: number,
  size: number,
): ApartmentListQuery {
  const query: ApartmentListQuery = { page, size }

  const code = filters.code.trim()
  if (code) query.code = code
  if (filters.floor !== undefined) query.floor = filters.floor
  if (filters.status !== 'ALL') query.status = filters.status
  if (filters.minArea !== undefined) query.minArea = filters.minArea
  if (filters.maxArea !== undefined) query.maxArea = filters.maxArea

  if (filters.ownerId?.trim()) query.ownerId = filters.ownerId.trim()
  if (filters.householdId?.trim()) query.householdId = filters.householdId.trim()

  return query
}
