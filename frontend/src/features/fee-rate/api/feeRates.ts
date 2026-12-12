import { apiClient } from '@/lib/api/client'
import type {
  FeeRate,
  FeeRateCloseRequest,
  FeeRateListQuery,
  FeeRateListResponse,
  FeeRateRequest,
} from '../types/feeRate'

const BASE_PATH = '/api/v1/fee-rates'

function toQueryParams(query: FeeRateListQuery): Record<string, string | number> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'effectiveFrom,asc',
  }
  if (query.feeCode) params.feeCode = query.feeCode
  if (query.effectiveMonth) params.effectiveMonth = query.effectiveMonth
  return params
}

export async function listFeeRates(query: FeeRateListQuery): Promise<FeeRateListResponse> {
  const response = await apiClient.get<FeeRateListResponse>(BASE_PATH, {
    params: toQueryParams(query),
  })
  return response.data
}

export async function getFeeRate(id: string): Promise<FeeRate> {
  const response = await apiClient.get<FeeRate>(`${BASE_PATH}/${id}`)
  return response.data
}

export async function createFeeRate(body: FeeRateRequest): Promise<FeeRate> {
  const response = await apiClient.post<FeeRate>(BASE_PATH, body)
  return response.data
}

export async function closeFeeRate(id: string, body: FeeRateCloseRequest): Promise<FeeRate> {
  const response = await apiClient.post<FeeRate>(`${BASE_PATH}/${id}/close`, body)
  return response.data
}
