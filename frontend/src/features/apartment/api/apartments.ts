import { apiClient } from '@/lib/api/client'
import type {
  Apartment,
  ApartmentListQuery,
  ApartmentListResponse,
  ApartmentRequest,
  ApartmentOwnership,
  ApartmentOccupancy,
  InitialOwnerRequest,
  OwnerTransferRequest,
  OccupancyRequest,
} from '../types/apartment'

const BASE_PATH = '/api/v1/apartments'

function toQueryParams(query: ApartmentListQuery): Record<string, string | number> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'code,asc',
  }

  const code = query.code?.trim()
  if (code) params.code = code
  if (query.floor !== undefined) params.floor = query.floor
  if (query.status !== undefined) params.status = query.status
  if (query.minArea !== undefined) params.minArea = query.minArea
  if (query.maxArea !== undefined) params.maxArea = query.maxArea

  if (query.ownerId?.trim()) params.ownerId = query.ownerId.trim()
  if (query.householdId?.trim()) params.householdId = query.householdId.trim()

  return params
}

// Thin functions over the shared Axios instance. Presentation components call
// these through the feature query hooks, never Axios directly.
export async function listApartments(query: ApartmentListQuery): Promise<ApartmentListResponse> {
  const response = await apiClient.get<ApartmentListResponse>(BASE_PATH, {
    params: toQueryParams(query),
  })
  return response.data
}

export async function getApartment(id: string): Promise<Apartment> {
  const response = await apiClient.get<Apartment>(`${BASE_PATH}/${id}`)
  return response.data
}

export async function createApartment(body: ApartmentRequest): Promise<Apartment> {
  const response = await apiClient.post<Apartment>(BASE_PATH, body)
  return response.data
}

export async function updateApartment(id: string, body: ApartmentRequest): Promise<Apartment> {
  const response = await apiClient.patch<Apartment>(`${BASE_PATH}/${id}`, body)
  return response.data
}

export async function retireApartment(id: string): Promise<Apartment> {
  const response = await apiClient.post<Apartment>(`${BASE_PATH}/${id}/retire`)
  return response.data
}

export async function restoreApartment(id: string): Promise<Apartment> {
  const response = await apiClient.post<Apartment>(`${BASE_PATH}/${id}/restore`)
  return response.data
}

export async function listOwnershipHistory(id: string): Promise<ApartmentOwnership[]> {
  const response = await apiClient.get<ApartmentOwnership[]>(`${BASE_PATH}/${id}/ownership-history`)
  return response.data
}

export async function transferOwner(
  id: string,
  body: OwnerTransferRequest,
): Promise<ApartmentOwnership> {
  const response = await apiClient.post<ApartmentOwnership>(
    `${BASE_PATH}/${id}/owner-transfer`,
    body,
  )
  return response.data
}

export async function assignInitialOwner(
  id: string,
  body: InitialOwnerRequest,
): Promise<ApartmentOwnership> {
  const response = await apiClient.post<ApartmentOwnership>(
    `${BASE_PATH}/${id}/initial-owner`,
    body,
  )
  return response.data
}

export async function startOccupancy(
  id: string,
  body: OccupancyRequest,
): Promise<ApartmentOccupancy> {
  const response = await apiClient.post<ApartmentOccupancy>(`${BASE_PATH}/${id}/occupancy`, body)
  return response.data
}

export async function endOccupancy(
  id: string,
  occupancyId: string,
  endDate: string,
): Promise<ApartmentOccupancy> {
  const response = await apiClient.post<ApartmentOccupancy>(
    `${BASE_PATH}/${id}/occupancy/${occupancyId}/end`,
    { endDate },
  )
  return response.data
}

export interface OwnerCandidate {
  id: string
  fullName: string
  email?: string | null
  nationalId?: string | null
}

export async function findOwnerCandidates(q: string): Promise<OwnerCandidate[]> {
  const response = await apiClient.get<{ items: OwnerCandidate[] }>('/api/v1/people', {
    params: { page: 0, size: 20, status: 'ACTIVE', ...(q.trim() ? { q: q.trim() } : {}) },
  })
  return response.data.items
}
