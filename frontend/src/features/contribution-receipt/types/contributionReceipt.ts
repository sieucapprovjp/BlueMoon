import type { FlatPage } from '@/features/billing/types/billing'
import type {
  PaymentMethod,
  ReceiptReversal,
  ReceiptStatus,
} from '@/features/payment-receipt/types/paymentReceipt'

export interface ContributionReceipt {
  id: string
  receiptNumber: string
  campaignId: string
  campaignName: string
  householdId: string
  householdOccupancyId: string
  apartmentId: string
  apartmentCode: string
  amount: number
  paidAt: string
  paymentMethod: PaymentMethod
  paymentReference?: string
  payerName: string
  payerPersonId?: string
  collectedBy: string
  note?: string
  status: ReceiptStatus
  reversal?: ReceiptReversal
  createdAt: string
}

export type ContributionReceiptListResponse = FlatPage<ContributionReceipt>

export interface ContributionReceiptListQuery {
  page: number
  size: number
  sort?: string
  receiptNumber?: string
  campaignId?: string
  householdId?: string
  paymentMethod?: PaymentMethod
  status?: ReceiptStatus
  paidFrom?: string
  paidTo?: string
}

export interface ContributionReceiptRequest {
  campaignId: string
  householdId: string
  amount: number
  paymentMethod: PaymentMethod
  paymentReference?: string
  payerName: string
  payerPersonId?: string
  note?: string
}
