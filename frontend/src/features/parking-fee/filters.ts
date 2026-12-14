import type { PaymentStatus, ChargeLifecycleStatus } from '@/features/billing/types/billing'
import type { ParkingChargeListQuery, ParkingFeeCode } from './types/parkingFee'

export interface ParkingChargeFilters {
  billingMonth: string
  feeCode: '' | ParkingFeeCode
  paymentStatus: '' | PaymentStatus
  status: '' | ChargeLifecycleStatus
}

export const EMPTY_PARKING_CHARGE_FILTERS: ParkingChargeFilters = {
  billingMonth: '',
  feeCode: '',
  paymentStatus: '',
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
    ...(filters.feeCode ? { feeCode: filters.feeCode } : {}),
    ...(filters.paymentStatus ? { paymentStatus: filters.paymentStatus } : {}),
    ...(filters.status ? { status: filters.status } : {}),
  }
}
