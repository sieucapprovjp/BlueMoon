import type { FlatPage } from '@/features/billing/types/billing'

export type VehicleType = 'MOTORCYCLE' | 'CAR'
export type VehicleStatus = 'ACTIVE' | 'ENDED'

export interface VehicleRegistration {
  id: string
  householdId: string
  apartmentId: string
  apartmentCode: string
  startDate: string
  /** First day outside the registration; null while the registration is open. */
  effectiveTo: string | null
  status: VehicleStatus
}

/** A vehicle with its registration history, newest first. */
export interface Vehicle {
  id: string
  plateNumber: string
  vehicleType: VehicleType
  registrations: VehicleRegistration[]
  createdAt: string
  updatedAt: string
}

export type VehicleListResponse = FlatPage<Vehicle>

export interface VehicleListQuery {
  page: number
  size: number
  sort?: string
  householdId?: string
  apartmentId?: string
  vehicleType?: VehicleType
  activeOn?: string
}

export interface VehicleRegisterRequest {
  householdId: string
  plateNumber: string
  vehicleType: VehicleType
  startDate: string
}

export interface VehicleUpdateRequest {
  plateNumber?: string
  vehicleType?: VehicleType
}

export interface VehicleDeregisterRequest {
  effectiveTo: string
}
