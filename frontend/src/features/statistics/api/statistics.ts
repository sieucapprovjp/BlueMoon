import { apiClient } from '@/lib/api/client'
import type {
  ContributionStatistics,
  ContributionStatisticsQuery,
  MandatoryFeeStatistics,
  MandatoryFeeStatisticsQuery,
} from '../types/statistics'

const BASE_PATH = '/api/v1/statistics'

export async function getMandatoryFeeStatistics(
  query: MandatoryFeeStatisticsQuery,
): Promise<MandatoryFeeStatistics> {
  const params: Record<string, string> = {}
  if (query.monthFrom) params.monthFrom = query.monthFrom
  if (query.monthTo) params.monthTo = query.monthTo
  if (query.feeCode) params.feeCode = query.feeCode
  const response = await apiClient.get<MandatoryFeeStatistics>(`${BASE_PATH}/mandatory-fees`, {
    params,
  })
  return response.data
}

export async function getContributionStatistics(
  query: ContributionStatisticsQuery,
): Promise<ContributionStatistics> {
  const params: Record<string, string> = {}
  if (query.paidFrom) params.paidFrom = query.paidFrom
  if (query.paidTo) params.paidTo = query.paidTo
  if (query.campaignId) params.campaignId = query.campaignId
  const response = await apiClient.get<ContributionStatistics>(`${BASE_PATH}/contributions`, {
    params,
  })
  return response.data
}
