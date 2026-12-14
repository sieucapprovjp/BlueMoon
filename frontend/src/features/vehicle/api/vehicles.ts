import { apiClient } from '@/lib/api/client'
import type {
  Vehicle,
  VehicleDeregisterRequest,
  VehicleDetail,
  VehicleListQuery,
  VehicleListResponse,
  VehicleRegisterRequest,
  VehicleUpdateRequest,
} from '../types/vehicle'

const BASE_PATH = '/api/v1/vehicles'

export async function listVehicles(query: VehicleListQuery): Promise<VehicleListResponse> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'startDate,desc',
  }
  if (query.householdId) params.householdId = query.householdId
  if (query.apartmentId) params.apartmentId = query.apartmentId
  if (query.vehicleType) params.vehicleType = query.vehicleType
  if (query.status) params.status = query.status
  if (query.activeOn) params.activeOn = query.activeOn
  if (query.plate) params.plate = query.plate
  const response = await apiClient.get<VehicleListResponse>(BASE_PATH, { params })
  return response.data
}

export async function getVehicle(id: string): Promise<VehicleDetail> {
  const response = await apiClient.get<VehicleDetail>(`${BASE_PATH}/${id}`)
  return response.data
}

export async function registerVehicle(body: VehicleRegisterRequest): Promise<Vehicle> {
  const response = await apiClient.post<Vehicle>(BASE_PATH, body)
  return response.data
}

export async function updateVehicle(id: string, body: VehicleUpdateRequest): Promise<Vehicle> {
  const response = await apiClient.patch<Vehicle>(`${BASE_PATH}/${id}`, body)
  return response.data
}

export async function deregisterVehicle(
  id: string,
  body: VehicleDeregisterRequest,
): Promise<Vehicle> {
  const response = await apiClient.post<Vehicle>(`${BASE_PATH}/${id}/deregister`, body)
  return response.data
}
