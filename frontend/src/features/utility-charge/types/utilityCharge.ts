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
  amountVnd: number
  dueDate: string
  readingFrom?: number
  readingTo?: number
  lifecycleStatus: ChargeLifecycleStatus
  replacesNoticeId?: string
  chargeId: string
  voidedAt?: string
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
  provider?: string
}

export interface UtilityNoticeRequest {
  apartmentId: string
  utilityType: UtilityType
  serviceMonth: string
  provider: string
  providerReference?: string
  amountVnd: number
  dueDate: string
  readingFrom?: number
  readingTo?: number
  replacesNoticeId?: string
}

export interface UtilityCharge {
  id: string
  utilityNoticeId: string
  apartmentId: string
  apartmentCode: string
  ownerPersonId: string
  utilityType: UtilityType
  serviceMonth: string
  provider: string
  dueDate: string
  amountDue: number
  lifecycleStatus: ChargeLifecycleStatus
  paymentStatus: PaymentStatus
  paidAmount: number
  outstandingAmount: number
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
  paymentStatus?: PaymentStatus
  apartmentId?: string
}
