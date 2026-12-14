import { apiClient } from '@/lib/api/client'
import type {
  UtilityChargeListQuery,
  UtilityChargeListResponse,
  UtilityNotice,
  UtilityNoticeListQuery,
  UtilityNoticeListResponse,
  UtilityNoticeReplaceRequest,
  UtilityNoticeRequest,
} from '../types/utilityCharge'

const NOTICES = '/api/v1/utility-notices'
const CHARGES = '/api/v1/utility-charges'

export async function listUtilityNotices(
  query: UtilityNoticeListQuery,
): Promise<UtilityNoticeListResponse> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'serviceMonth,desc',
  }
  if (query.serviceMonth) params.serviceMonth = query.serviceMonth
  if (query.utilityType) params.utilityType = query.utilityType
  if (query.status) params.status = query.status
  if (query.apartmentId) params.apartmentId = query.apartmentId
  const response = await apiClient.get<UtilityNoticeListResponse>(NOTICES, { params })
  return response.data
}

export async function getUtilityNotice(id: string): Promise<UtilityNotice> {
  const response = await apiClient.get<UtilityNotice>(`${NOTICES}/${id}`)
  return response.data
}

export async function createUtilityNotice(body: UtilityNoticeRequest): Promise<UtilityNotice> {
  const response = await apiClient.post<UtilityNotice>(NOTICES, body)
  return response.data
}

export async function voidUtilityNotice(id: string, reason: string): Promise<UtilityNotice> {
  const response = await apiClient.post<UtilityNotice>(`${NOTICES}/${id}/void`, { reason })
  return response.data
}

export async function listUtilityCharges(
  query: UtilityChargeListQuery,
): Promise<UtilityChargeListResponse> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'serviceMonth,desc',
  }
  if (query.serviceMonth) params.serviceMonth = query.serviceMonth
  if (query.utilityType) params.utilityType = query.utilityType
  if (query.status) params.status = query.status
  if (query.apartmentId) params.apartmentId = query.apartmentId
  const response = await apiClient.get<UtilityChargeListResponse>(CHARGES, { params })
  return response.data
}

export async function replaceUtilityNotice(
  id: string,
  body: UtilityNoticeReplaceRequest,
): Promise<UtilityNotice> {
  const response = await apiClient.post<UtilityNotice>(`${NOTICES}/${id}/replace`, body)
  return response.data
}
