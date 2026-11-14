// Types mirror the `Apartment*` schemas in contracts/openapi.yaml.
// Keep them in sync with the contract, not with backend internals.

export type ApartmentStatus = 'ACTIVE' | 'RETIRED'

export interface Apartment {
  id: string
  code: string
  floor: number
  areaSquareMeters: number
  createdAt: string
  updatedAt: string
  /** Omitted by the API while the apartment is active (`nullable` in the contract). */
  retiredAt?: string | null
}

export interface ApartmentRequest {
  code: string
  floor: number
  areaSquareMeters: number
}

export interface PageMetadata {
  page: number
  size: number
  totalElements: number
  totalPages: number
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
}
