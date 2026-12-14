import type { FlatPage } from '@/features/billing/types/billing'

export type VehicleType = 'MOTORCYCLE' | 'CAR'
export type VehicleStatus = 'ACTIVE' | 'ENDED'

export interface VehicleRegistration {
  id: string
  householdId: string
  headName?: string
  apartmentId?: string
  apartmentCode?: string
  startDate: string
  /** First day outside the registration; absent while the registration is open. */
  endDate?: string
  status: VehicleStatus
}

export interface Vehicle {
  id: string
  plateNumber: string
  vehicleType: VehicleType
  description?: string
  status: VehicleStatus
  /** The latest registration of the vehicle. */
  registration: VehicleRegistration
  createdAt: string
  updatedAt: string
}

export interface VehicleDetail extends Vehicle {
  registrations: VehicleRegistration[]
}

export type VehicleListResponse = FlatPage<Vehicle>

export interface VehicleListQuery {
  page: number
  size: number
  sort?: string
  householdId?: string
  apartmentId?: string
  vehicleType?: VehicleType
  status?: VehicleStatus
  activeOn?: string
  plate?: string
}

export interface VehicleRegisterRequest {
  plateNumber: string
  vehicleType: VehicleType
  householdId: string
  startDate: string
  description?: string
}

export interface VehicleUpdateRequest {
  plateNumber?: string
  vehicleType?: VehicleType
  description?: string
}

export interface VehicleDeregisterRequest {
  endDate: string
}
