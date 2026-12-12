import type { FeeCode, FeeRateListQuery } from './types/feeRate'

export interface FeeRateFilters {
  feeCode: '' | FeeCode
  effectiveMonth: string
}

export const EMPTY_FILTERS: FeeRateFilters = {
  feeCode: '',
  effectiveMonth: '',
}

export function hasActiveFilters(filters: FeeRateFilters): boolean {
  return Boolean(filters.feeCode || filters.effectiveMonth)
}

export function isFirstOfMonth(value: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false
  const date = new Date(`${value}T00:00:00Z`)
  return (
    !Number.isNaN(date.getTime()) &&
    date.toISOString().slice(0, 10) === value &&
    date.getUTCDate() === 1
  )
}

export function validateFilters(filters: FeeRateFilters): { effectiveMonth?: string } {
  if (filters.effectiveMonth && !isFirstOfMonth(filters.effectiveMonth)) {
    return { effectiveMonth: 'Chọn ngày đầu tiên của tháng.' }
  }
  return {}
}

export function toListQuery(filters: FeeRateFilters, page: number, size: number): FeeRateListQuery {
  return {
    page,
    size,
    sort: 'effectiveFrom,asc',
    ...(filters.feeCode ? { feeCode: filters.feeCode } : {}),
    ...(filters.effectiveMonth ? { effectiveMonth: filters.effectiveMonth } : {}),
  }
}
