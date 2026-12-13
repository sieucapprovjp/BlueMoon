import { apiClient } from '@/lib/api/client'
import type {
  BillingConfirmRequest,
  BillingCycle,
  BillingCycleListQuery,
  BillingCycleListResponse,
  BillingCyclePreview,
  MandatoryChargeListQuery,
  MandatoryChargeListResponse,
} from '../types/billing'

const CYCLES = '/api/v1/billing-cycles'
const CHARGES = '/api/v1/mandatory-charges'

export async function previewBillingCycle(month: string): Promise<BillingCyclePreview> {
  const response = await apiClient.get<BillingCyclePreview>(`${CYCLES}/preview`, {
    params: { month },
  })
  return response.data
}

export async function listBillingCycles(
  query: BillingCycleListQuery,
): Promise<BillingCycleListResponse> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'billingMonth,desc',
  }
  if (query.monthFrom) params.monthFrom = query.monthFrom
  if (query.monthTo) params.monthTo = query.monthTo
  const response = await apiClient.get<BillingCycleListResponse>(CYCLES, { params })
  return response.data
}

export async function confirmBillingCycle(body: BillingConfirmRequest): Promise<BillingCycle> {
  const response = await apiClient.post<BillingCycle>(CYCLES, body)
  return response.data
}

export async function listMandatoryCharges(
  query: MandatoryChargeListQuery,
): Promise<MandatoryChargeListResponse> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'apartmentCode,asc',
  }
  if (query.billingMonth) params.billingMonth = query.billingMonth
  if (query.feeCode) params.feeCode = query.feeCode
  if (query.status) params.status = query.status
  if (query.paymentStatus) params.paymentStatus = query.paymentStatus
  const response = await apiClient.get<MandatoryChargeListResponse>(CHARGES, { params })
  return response.data
}
