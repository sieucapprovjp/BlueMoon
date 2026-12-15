import type { BillingPreviewWarning } from '@/features/billing/types/billing'
import type {
  ChargeLifecycleStatus,
  FlatPage,
  PaymentStatus,
} from '@/features/billing/types/billing'
import type { VehicleType } from '@/features/vehicle/types/vehicle'

export type ParkingFeeCode = 'MOTORCYCLE_PARKING' | 'CAR_PARKING'

export interface ParkingRate {
  id: string
  feeCode: ParkingFeeCode
  rateVndPerVehicle: number
  effectiveFrom: string
  effectiveTo?: string
  createdAt: string
  updatedAt: string
}

export type ParkingRateListResponse = FlatPage<ParkingRate>

export interface ParkingRateListQuery {
  page: number
  size: number
  sort?: string
  feeCode?: ParkingFeeCode
  effectiveMonth?: string
}

export interface ParkingRateRequest {
  feeCode: ParkingFeeCode
  rateVndPerVehicle: number
  effectiveFrom: string
  effectiveTo?: string
}

export interface ParkingRateCloseRequest {
  effectiveTo: string
}

export interface ParkingPreviewRow {
  apartmentId: string
  apartmentCode: string
  /** Omitted when the apartment has no owner on the first day of the month. */
  ownerPersonId?: string
  vehicleId: string
  vehicleRegistrationId: string
  plateNumber: string
  vehicleType: VehicleType
  feeCode: ParkingFeeCode
  rateVndPerVehicle: number
  amountDue: number
}

/** The preview is computed and never persisted. */
export interface ParkingPreview {
  billingMonth: string
  items: ParkingPreviewRow[]
  vehicleCount: number
  totalAmountDue: number
  /** One APARTMENT_WITHOUT_OWNER entry per apartment whose billable vehicles have no owner. */
  warnings: BillingPreviewWarning[]
}

export interface ParkingCharge {
  id: string
  billingCycleId: string
  billingMonth: string
  dueDate: string
  apartmentId: string
  apartmentCode: string
  ownerPersonId: string
  vehicleId: string
  vehicleRegistrationId: string
  plateNumber: string
  vehicleType: VehicleType
  feeRateId: string
  feeCode: ParkingFeeCode
  rateVndPerVehicle: number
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

export interface ParkingBatch {
  billingMonth: string
  chargeCount: number
  totalAmountDue: number
  items: ParkingCharge[]
}

/** The server answers 201 for a new batch and 200 when the month had already been confirmed. */
export interface ParkingConfirmation {
  batch: ParkingBatch
  created: boolean
}

export type ParkingChargeListResponse = FlatPage<ParkingCharge>

export interface ParkingChargeListQuery {
  page: number
  size: number
  sort?: string
  billingMonth?: string
  status?: ChargeLifecycleStatus
  apartmentId?: string
  householdId?: string
}
