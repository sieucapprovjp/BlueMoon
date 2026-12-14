import { apiClient } from '@/lib/api/client'
import type {
  ParkingCharge,
  ParkingChargeListQuery,
  ParkingChargeListResponse,
  ParkingConfirmation,
  ParkingBatch,
  ParkingPreview,
  ParkingRate,
  ParkingRateCloseRequest,
  ParkingRateListQuery,
  ParkingRateListResponse,
  ParkingRateRequest,
} from '../types/parkingFee'

const RATES = '/api/v1/vehicle-fee-rates'
const CHARGES = '/api/v1/parking-charges'

export async function listParkingRates(
  query: ParkingRateListQuery,
): Promise<ParkingRateListResponse> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'effectiveFrom,asc',
  }
  if (query.feeCode) params.feeCode = query.feeCode
  if (query.effectiveMonth) params.effectiveMonth = query.effectiveMonth
  const response = await apiClient.get<ParkingRateListResponse>(RATES, { params })
  return response.data
}

export async function createParkingRate(body: ParkingRateRequest): Promise<ParkingRate> {
  const response = await apiClient.post<ParkingRate>(RATES, body)
  return response.data
}

export async function closeParkingRate(
  id: string,
  body: ParkingRateCloseRequest,
): Promise<ParkingRate> {
  const response = await apiClient.post<ParkingRate>(`${RATES}/${id}/close`, body)
  return response.data
}

export async function previewParkingCharges(month: string): Promise<ParkingPreview> {
  const response = await apiClient.get<ParkingPreview>(`${CHARGES}/preview`, { params: { month } })
  return response.data
}

export async function confirmParkingCharges(month: string): Promise<ParkingConfirmation> {
  const response = await apiClient.post<ParkingBatch>(CHARGES, { month })
  return { batch: response.data, created: response.status === 201 }
}

export async function listParkingCharges(
  query: ParkingChargeListQuery,
): Promise<ParkingChargeListResponse> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'billingMonth,desc',
  }
  if (query.billingMonth) params.billingMonth = query.billingMonth
  if (query.feeCode) params.feeCode = query.feeCode
  if (query.status) params.status = query.status
  if (query.paymentStatus) params.paymentStatus = query.paymentStatus
  if (query.apartmentId) params.apartmentId = query.apartmentId
  if (query.householdId) params.householdId = query.householdId
  const response = await apiClient.get<ParkingChargeListResponse>(CHARGES, { params })
  return response.data
}

export async function voidParkingCharge(id: string, reason: string): Promise<ParkingCharge> {
  const response = await apiClient.post<ParkingCharge>(`${CHARGES}/${id}/void`, { reason })
  return response.data
}

export async function replaceParkingCharge(id: string): Promise<ParkingCharge> {
  const response = await apiClient.post<ParkingCharge>(`${CHARGES}/${id}/replacement`, {})
  return response.data
}
