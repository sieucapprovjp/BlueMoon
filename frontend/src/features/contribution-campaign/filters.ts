import type { CampaignListQuery, CampaignStatus } from './types/campaign'

export interface CampaignFilters {
  q: string
  status: '' | CampaignStatus
  dateFrom: string
  dateTo: string
}

export const EMPTY_FILTERS: CampaignFilters = {
  q: '',
  status: '',
  dateFrom: '',
  dateTo: '',
}

export function hasActiveFilters(filters: CampaignFilters): boolean {
  return Boolean(filters.q.trim() || filters.status || filters.dateFrom || filters.dateTo)
}

function isCalendarDate(value: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false
  const date = new Date(`${value}T00:00:00Z`)
  return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value
}

export function validateFilters(
  filters: CampaignFilters,
): Partial<Record<'dateFrom' | 'dateTo', string>> {
  const errors: Partial<Record<'dateFrom' | 'dateTo', string>> = {}
  if (filters.dateFrom && !isCalendarDate(filters.dateFrom)) {
    errors.dateFrom = 'Ngày không hợp lệ.'
  }
  if (filters.dateTo && !isCalendarDate(filters.dateTo)) {
    errors.dateTo = 'Ngày không hợp lệ.'
  }
  if (!errors.dateFrom && !errors.dateTo && filters.dateFrom && filters.dateTo) {
    if (filters.dateFrom >= filters.dateTo) errors.dateTo = 'Ngày kết thúc phải sau ngày bắt đầu.'
  }
  return errors
}

export function toListQuery(
  filters: CampaignFilters,
  page: number,
  size: number,
): CampaignListQuery {
  const q = filters.q.trim()
  return {
    page,
    size,
    sort: 'startDate,desc',
    ...(q ? { q } : {}),
    ...(filters.status ? { status: filters.status } : {}),
    ...(filters.dateFrom ? { dateFrom: filters.dateFrom } : {}),
    ...(filters.dateTo ? { dateTo: filters.dateTo } : {}),
  }
}
