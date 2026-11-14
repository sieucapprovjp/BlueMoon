import type { ApartmentListQuery, ApartmentStatus } from './types/apartment'

/** `ALL` is a UI-only value; the API has no wildcard status. */
export type ApartmentStatusFilter = ApartmentStatus | 'ALL'

export interface ApartmentFilters {
  code: string
  status: ApartmentStatusFilter
  floor?: number
  minArea?: number
  maxArea?: number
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
    filters.maxArea !== undefined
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

  return query
}
