import { apiClient } from '@/lib/api/client'
import type {
  CampaignListQuery,
  CampaignListResponse,
  CampaignRequest,
  ContributionCampaign,
} from '../types/campaign'

const BASE_PATH = '/api/v1/contribution-campaigns'

function toQueryParams(query: CampaignListQuery): Record<string, string | number> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'startDate,desc',
  }
  if (query.q) params.q = query.q
  if (query.status) params.status = query.status
  if (query.dateFrom) params.dateFrom = query.dateFrom
  if (query.dateTo) params.dateTo = query.dateTo
  return params
}

export async function listCampaigns(query: CampaignListQuery): Promise<CampaignListResponse> {
  const response = await apiClient.get<CampaignListResponse>(BASE_PATH, {
    params: toQueryParams(query),
  })
  return response.data
}

export async function getCampaign(id: string): Promise<ContributionCampaign> {
  const response = await apiClient.get<ContributionCampaign>(`${BASE_PATH}/${id}`)
  return response.data
}

export async function createCampaign(body: CampaignRequest): Promise<ContributionCampaign> {
  const response = await apiClient.post<ContributionCampaign>(BASE_PATH, body)
  return response.data
}

export async function updateCampaign(
  id: string,
  body: CampaignRequest,
): Promise<ContributionCampaign> {
  const response = await apiClient.put<ContributionCampaign>(`${BASE_PATH}/${id}`, body)
  return response.data
}

export async function activateCampaign(id: string): Promise<ContributionCampaign> {
  const response = await apiClient.post<ContributionCampaign>(`${BASE_PATH}/${id}/activate`)
  return response.data
}

export async function closeCampaign(id: string): Promise<ContributionCampaign> {
  const response = await apiClient.post<ContributionCampaign>(`${BASE_PATH}/${id}/close`)
  return response.data
}

export async function cancelCampaign(id: string): Promise<ContributionCampaign> {
  const response = await apiClient.post<ContributionCampaign>(`${BASE_PATH}/${id}/cancel`)
  return response.data
}
