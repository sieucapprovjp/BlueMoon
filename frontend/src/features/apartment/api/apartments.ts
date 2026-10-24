import { apiClient } from '@/lib/api/client'
import type {
  Apartment,
  ApartmentListQuery,
  ApartmentListResponse,
  ApartmentRequest,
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
