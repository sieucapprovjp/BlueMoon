import type { ChargeLifecycleStatus } from '@/features/billing/types/billing'
import type {
  UtilityChargeListQuery,
  UtilityNoticeListQuery,
  UtilityType,
} from './types/utilityCharge'

export interface UtilityFilters {
  serviceMonth: string
  utilityType: '' | UtilityType
  status: '' | ChargeLifecycleStatus
}

export const EMPTY_UTILITY_FILTERS: UtilityFilters = {
  serviceMonth: '',
  utilityType: '',
  status: '',
}

export const UTILITY_PAGE_SIZE = 20

function toQuery(filters: UtilityFilters, page: number): UtilityNoticeListQuery {
  return {
    page,
    size: UTILITY_PAGE_SIZE,
    sort: 'serviceMonth,desc',
    ...(filters.serviceMonth ? { serviceMonth: filters.serviceMonth } : {}),
    ...(filters.utilityType ? { utilityType: filters.utilityType } : {}),
    ...(filters.status ? { status: filters.status } : {}),
  }
}

export function toNoticeQuery(filters: UtilityFilters, page: number): UtilityNoticeListQuery {
  return toQuery(filters, page)
}

export function toUtilityChargeQuery(
  filters: UtilityFilters,
  page: number,
): UtilityChargeListQuery {
  return toQuery(filters, page)
}
