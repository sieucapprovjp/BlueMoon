import type { FeeCode } from '@/features/fee-rate/types/feeRate'

export type PaymentStatus = 'UNPAID' | 'PARTIALLY_PAID' | 'PAID' | 'OVERDUE'
export type ChargeLifecycleStatus = 'ACTIVE' | 'VOID'

export interface FlatPage<T> {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface BillingRateSnapshot {
  feeCode: FeeCode
  feeRateId: string
  rateVndPerSquareMeter: number
  effectiveFrom: string
  effectiveTo?: string
}

export interface BillingFeeTotal {
  feeCode: FeeCode
  chargeCount: number
  totalAmountDue: number
}

export interface BillingPreviewCharge {
  feeCode: FeeCode
  rateVndPerSquareMeter: number
  amountDue: number
}

export interface BillingPreviewApartment {
  apartmentId: string
  apartmentCode: string
  ownerPersonId?: string
  areaSquareMeters: number
  charges: BillingPreviewCharge[]
}

export interface BillingPreviewWarning {
  code: string
  apartmentId?: string
  apartmentCode?: string
  message?: string
}

export interface BillingCyclePreview {
  month: string
  rates: BillingRateSnapshot[]
  totals: BillingFeeTotal[]
  apartments: BillingPreviewApartment[]
  warnings: BillingPreviewWarning[]
}

export interface BillingCycle {
  id: string
  billingMonth: string
  dueDate: string
  confirmedAt: string
  chargeCount: number
  totalAmountDue: number
}

export type BillingCycleListResponse = FlatPage<BillingCycle>

export interface BillingCycleListQuery {
  page: number
  size: number
  sort?: string
  monthFrom?: string
  monthTo?: string
}

export interface BillingConfirmRequest {
  month: string
  dueDate: string
}

export interface MandatoryCharge {
  id: string
  billingCycleId: string
  billingMonth: string
  dueDate: string
  apartmentId: string
  apartmentCode: string
  ownerPersonId: string
  feeRateId: string
  feeCode: FeeCode
  areaSquareMeters: number
  rateVndPerSquareMeter: number
  amountDue: number
  lifecycleStatus: ChargeLifecycleStatus
  paymentStatus: PaymentStatus
  paidAmount: number
  outstandingAmount: number
  replacesChargeId?: string
  voidedAt?: string
  voidReason?: string
  createdAt: string
}

export type MandatoryChargeListResponse = FlatPage<MandatoryCharge>

export interface MandatoryChargeListQuery {
  page: number
  size: number
  sort?: string
  billingMonth?: string
  feeCode?: FeeCode
  status?: ChargeLifecycleStatus
  paymentStatus?: PaymentStatus
}
