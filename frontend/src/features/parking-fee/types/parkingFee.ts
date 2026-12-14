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

export interface ParkingPreviewRate {
  feeCode: ParkingFeeCode
  vehicleFeeRateId: string
  rateVndPerVehicle: number
}

export interface ParkingPreviewTotal {
  feeCode: ParkingFeeCode
  vehicleCount: number
  totalAmount: number
}

export interface ParkingPreviewLine {
  vehicleRegistrationId: string
  plateNumber: string
  vehicleType: VehicleType
  householdId: string
  apartmentId: string
  apartmentCode: string
  ownerPersonId: string
  feeCode: ParkingFeeCode
  vehicleFeeRateId: string
  rateVndPerVehicle: number
  amountDue: number
}

export type ParkingWarningCode = 'APARTMENT_WITHOUT_OWNER' | 'HOUSEHOLD_WITHOUT_OCCUPANCY'

export interface ParkingPreviewWarning {
  code: ParkingWarningCode
  vehicleRegistrationId: string
  plateNumber: string
  apartmentCode?: string
}

export interface ParkingPreview {
  month: string
  rates: ParkingPreviewRate[]
  totals: ParkingPreviewTotal[]
  items: ParkingPreviewLine[]
  warnings: ParkingPreviewWarning[]
}

export interface ParkingBatch {
  billingCycleId: string
  billingMonth: string
  dueDate: string
  chargeCount: number
  totalAmountDue: number
}

/** The server answers 201 for a new batch and 200 when the month had already been confirmed. */
export interface ParkingConfirmation {
  batch: ParkingBatch
  created: boolean
}

export interface ParkingCharge {
  id: string
  billingCycleId: string
  billingMonth: string
  dueDate: string
  vehicleRegistrationId: string
  plateNumber: string
  householdId: string
  apartmentId: string
  apartmentCode: string
  ownerPersonId: string
  vehicleFeeRateId: string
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

export type ParkingChargeListResponse = FlatPage<ParkingCharge>

export interface ParkingChargeListQuery {
  page: number
  size: number
  sort?: string
  billingMonth?: string
  feeCode?: ParkingFeeCode
  status?: ChargeLifecycleStatus
  paymentStatus?: PaymentStatus
  apartmentId?: string
  householdId?: string
}
