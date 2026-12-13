import type { FlatPage } from '@/features/billing/types/billing'
import type { FeeCode } from '@/features/fee-rate/types/feeRate'

export type PaymentMethod = 'CASH' | 'BANK_TRANSFER'
export type ReceiptStatus = 'EFFECTIVE' | 'REVERSED'

export interface ReceiptReversal {
  reason: string
  reversedAt: string
  reversedBy: string
}

export interface PaymentAllocation {
  id: string
  mandatoryChargeId: string
  apartmentId: string
  apartmentCode: string
  billingMonth: string
  feeCode: FeeCode
  amount: number
}

export interface PaymentReceipt {
  id: string
  receiptNumber: string
  totalAmount: number
  paidAt: string
  paymentMethod: PaymentMethod
  paymentReference?: string
  payerName: string
  payerPersonId?: string
  collectedBy: string
  note?: string
  status: ReceiptStatus
  allocations: PaymentAllocation[]
  reversal?: ReceiptReversal
  createdAt: string
}

export type PaymentReceiptListResponse = FlatPage<PaymentReceipt>

export interface PaymentReceiptListQuery {
  page: number
  size: number
  sort?: string
  receiptNumber?: string
  paymentMethod?: PaymentMethod
  status?: ReceiptStatus
  paidFrom?: string
  paidTo?: string
}

export interface PaymentAllocationRequest {
  mandatoryChargeId: string
  amount: number
}

export interface PaymentReceiptRequest {
  totalAmount: number
  paymentMethod: PaymentMethod
  paymentReference?: string
  payerName: string
  payerPersonId?: string
  note?: string
  allocations: PaymentAllocationRequest[]
}

export interface ReceiptReverseRequest {
  reason: string
}
