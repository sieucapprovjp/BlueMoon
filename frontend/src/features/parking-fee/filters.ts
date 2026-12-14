import type { ChargeLifecycleStatus } from '@/features/billing/types/billing'
import type { ParkingChargeListQuery } from './types/parkingFee'

export interface ParkingChargeFilters {
  billingMonth: string
  status: '' | ChargeLifecycleStatus
}

export const EMPTY_PARKING_CHARGE_FILTERS: ParkingChargeFilters = {
  billingMonth: '',
  status: '',
}

export const PARKING_CHARGE_PAGE_SIZE = 20

export function toParkingChargeQuery(
  filters: ParkingChargeFilters,
  page: number,
): ParkingChargeListQuery {
  return {
    page,
    size: PARKING_CHARGE_PAGE_SIZE,
    sort: 'billingMonth,desc',
    ...(filters.billingMonth ? { billingMonth: filters.billingMonth } : {}),
    ...(filters.status ? { status: filters.status } : {}),
  }
}
