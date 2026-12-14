import { normalizePlate } from './validation'
import type { VehicleListQuery, VehicleStatus, VehicleType } from './types/vehicle'

export interface VehicleFilters {
  plate: string
  vehicleType: '' | VehicleType
  status: '' | VehicleStatus
}

export const EMPTY_VEHICLE_FILTERS: VehicleFilters = { plate: '', vehicleType: '', status: '' }

export const VEHICLE_PAGE_SIZE = 20

export function hasActiveVehicleFilters(filters: VehicleFilters): boolean {
  return Boolean(filters.plate.trim() || filters.vehicleType || filters.status)
}

export function toVehicleQuery(filters: VehicleFilters, page: number): VehicleListQuery {
  const plate = normalizePlate(filters.plate)
  return {
    page,
    size: VEHICLE_PAGE_SIZE,
    sort: 'startDate,desc',
    ...(plate ? { plate } : {}),
    ...(filters.vehicleType ? { vehicleType: filters.vehicleType } : {}),
    ...(filters.status ? { status: filters.status } : {}),
  }
}
