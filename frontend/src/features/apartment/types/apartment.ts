// Types mirror the `Apartment*` schemas in contracts/openapi.yaml.
// Keep them in sync with the contract, not with backend internals.

import type { PageMetadata } from '@/lib/api/types'

export type ApartmentStatus = 'ACTIVE' | 'RETIRED'
export type OccupancyType = 'OWNER_OCCUPIED' | 'TENANT'
export type OccupancyStatus = 'VACANT' | OccupancyType

export interface Apartment {
  id: string
  code: string
  floor: number
  areaSquareMeters: number
  createdAt: string
  updatedAt: string
  /** Omitted by the API while the apartment is active (`nullable` in the contract). */
  retiredAt?: string | null
  occupancyStatus?: OccupancyStatus
  currentOwner?: { id: string }
  currentHousehold?: { id: string; occupancyId: string; occupancyStartDate: string }
}

export interface ApartmentRequest {
  code: string
  floor: number
  areaSquareMeters: number
}

export interface ApartmentListResponse {
  items: Apartment[]
  page: PageMetadata
}

export interface ApartmentListQuery {
  page: number
  size: number
  sort?: string
  code?: string
  floor?: number
  status?: ApartmentStatus
  minArea?: number
  maxArea?: number
  ownerId?: string
  householdId?: string
}

export interface ApartmentOwnership {
  id: string
  apartmentId: string
  ownerId: string
  startDate: string
  endDate?: string
}

export interface ApartmentOccupancy {
  id: string
  apartmentId: string
  householdId: string
  occupancyType: OccupancyType
  startDate: string
  endDate?: string
}

export interface OwnerTransferRequest {
  newOwnerId: string
  effectiveDate: string
  changeNote?: string
}

export interface InitialOwnerRequest {
  ownerId: string
  startDate: string
  changeNote?: string
}

export interface OccupancyRequest {
  householdId: string
  occupancyType: OccupancyType
  startDate: string
}
