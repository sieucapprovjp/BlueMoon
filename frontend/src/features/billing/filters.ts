import type { FeeCode } from '@/features/fee-rate/types/feeRate'
import type { MandatoryChargeListQuery, PaymentStatus } from './types/billing'

export interface ChargeFilters {
  billingMonth: string
  feeCode: '' | FeeCode
  paymentStatus: '' | PaymentStatus
}

export const EMPTY_CHARGE_FILTERS: ChargeFilters = {
  billingMonth: '',
  feeCode: '',
  paymentStatus: '',
}

export const CHARGE_PAGE_SIZE = 20

export function toChargeQuery(filters: ChargeFilters, page: number): MandatoryChargeListQuery {
  return {
    page,
    size: CHARGE_PAGE_SIZE,
    sort: 'apartmentCode,asc',
    ...(filters.billingMonth ? { billingMonth: filters.billingMonth } : {}),
    ...(filters.feeCode ? { feeCode: filters.feeCode } : {}),
    ...(filters.paymentStatus ? { paymentStatus: filters.paymentStatus } : {}),
  }
}
