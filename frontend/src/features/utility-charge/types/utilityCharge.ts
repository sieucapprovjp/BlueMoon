import type {
  ChargeLifecycleStatus,
  FlatPage,
  PaymentStatus,
} from '@/features/billing/types/billing'

export type UtilityType = 'ELECTRICITY' | 'WATER' | 'INTERNET'

export interface UtilityNotice {
  id: string
  apartmentId: string
  apartmentCode: string
  utilityType: UtilityType
  serviceMonth: string
  provider: string
  providerReference?: string
  ownerPersonId: string
  amount: number
  readingFrom: number | null
  readingTo: number | null
  lifecycleStatus: ChargeLifecycleStatus
  utilityChargeId: string
  replacesNoticeId?: string
  voidReason?: string
  createdAt: string
}

export type UtilityNoticeListResponse = FlatPage<UtilityNotice>

export interface UtilityNoticeListQuery {
  page: number
  size: number
  sort?: string
  serviceMonth?: string
  utilityType?: UtilityType
  status?: ChargeLifecycleStatus
  apartmentId?: string
}

export interface UtilityNoticeRequest {
  apartmentId: string
  utilityType: UtilityType
  serviceMonth: string
  provider: string
  providerReference?: string
  amount: number
  readingFrom?: number
  readingTo?: number
}

/** A replacement keeps the predecessor's business key and records why it was corrected. */
export interface UtilityNoticeReplaceRequest extends UtilityNoticeRequest {
  reason: string
}

export interface UtilityCharge {
  id: string
  noticeId: string
  apartmentId: string
  apartmentCode: string
  ownerPersonId: string
  utilityType: UtilityType
  serviceMonth: string
  provider: string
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

export type UtilityChargeListResponse = FlatPage<UtilityCharge>

export interface UtilityChargeListQuery {
  page: number
  size: number
  sort?: string
  serviceMonth?: string
  utilityType?: UtilityType
  status?: ChargeLifecycleStatus
  apartmentId?: string
}
