import type { ChargeLifecycleStatus, PaymentStatus } from '@/features/billing/types/billing'
import type {
  UtilityChargeListQuery,
  UtilityNoticeListQuery,
  UtilityType,
} from './types/utilityCharge'

export interface UtilityFilters {
  serviceMonth: string
  utilityType: '' | UtilityType
  status: '' | ChargeLifecycleStatus
  paymentStatus: '' | PaymentStatus
  provider: string
}

export const EMPTY_UTILITY_FILTERS: UtilityFilters = {
  serviceMonth: '',
  utilityType: '',
  status: '',
  paymentStatus: '',
  provider: '',
}

export const UTILITY_PAGE_SIZE = 20

export function toNoticeQuery(filters: UtilityFilters, page: number): UtilityNoticeListQuery {
  const provider = filters.provider.trim()
  return {
    page,
    size: UTILITY_PAGE_SIZE,
    sort: 'serviceMonth,desc',
    ...(filters.serviceMonth ? { serviceMonth: filters.serviceMonth } : {}),
    ...(filters.utilityType ? { utilityType: filters.utilityType } : {}),
    ...(filters.status ? { status: filters.status } : {}),
    ...(provider ? { provider } : {}),
  }
}

export function toUtilityChargeQuery(
  filters: UtilityFilters,
  page: number,
): UtilityChargeListQuery {
  return {
    page,
    size: UTILITY_PAGE_SIZE,
    sort: 'serviceMonth,desc',
    ...(filters.serviceMonth ? { serviceMonth: filters.serviceMonth } : {}),
    ...(filters.utilityType ? { utilityType: filters.utilityType } : {}),
    ...(filters.status ? { status: filters.status } : {}),
    ...(filters.paymentStatus ? { paymentStatus: filters.paymentStatus } : {}),
  }
}
