import type { FlatPage } from '@/features/billing/types/billing'
import type { FeeCode } from '@/features/fee-rate/types/feeRate'
import type { ParkingFeeCode as VehicleFeeCode } from '@/features/parking-fee/types/parkingFee'
import type { UtilityType } from '@/features/utility-charge/types/utilityCharge'

export type PaymentMethod = 'CASH' | 'BANK_TRANSFER'
export type ReceiptStatus = 'EFFECTIVE' | 'REVERSED'

export interface ReceiptReversal {
  reason: string
  reversedAt: string
  reversedBy: string
}

export type ChargeFamily = 'MANDATORY' | 'PARKING' | 'UTILITY'

/** A receipt line settles exactly one charge; the family says which charge table it points to. */
export interface PaymentAllocation {
  id: string
  chargeFamily: ChargeFamily
  /** The month the charge belongs to: billing month, or service month for utilities. */
  serviceMonth: string
  mandatoryChargeId?: string
  parkingChargeId?: string
  utilityChargeId?: string
  apartmentId: string
  apartmentCode: string
  /** Present for MANDATORY and PARKING allocations. */
  billingMonth?: string
  /** MANDATORY only. */
  feeCode?: FeeCode
  /** PARKING only. */
  vehicleFeeCode?: VehicleFeeCode
  vehicleRegistrationId?: string
  /** UTILITY only. */
  utilityType?: UtilityType
  provider?: string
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

/** Exactly one of the three charge ids must be set. */
export interface PaymentAllocationRequest {
  mandatoryChargeId?: string
  parkingChargeId?: string
  utilityChargeId?: string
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
