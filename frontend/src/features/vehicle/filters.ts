import type { VehicleListQuery, VehicleType } from './types/vehicle'

export interface VehicleFilters {
  vehicleType: '' | VehicleType
  /** Business date (YYYY-MM-DD) the registration must cover. */
  activeOn: string
}

export const EMPTY_VEHICLE_FILTERS: VehicleFilters = { vehicleType: '', activeOn: '' }
export const VEHICLE_PAGE_SIZE = 20

export function hasActiveVehicleFilters(filters: VehicleFilters): boolean {
  return Boolean(filters.vehicleType || filters.activeOn)
}

export function toVehicleQuery(filters: VehicleFilters, page: number): VehicleListQuery {
  return {
    page,
    size: VEHICLE_PAGE_SIZE,
    sort: 'createdAt,desc',
    ...(filters.vehicleType ? { vehicleType: filters.vehicleType } : {}),
    ...(filters.activeOn ? { activeOn: filters.activeOn } : {}),
  }
}
