import { useQuery } from '@tanstack/react-query'
import { getContributionStatistics, getMandatoryFeeStatistics } from '../api/statistics'
import type { ContributionStatisticsQuery, MandatoryFeeStatisticsQuery } from '../types/statistics'

export const statisticsKeys = {
  all: ['statistics'] as const,
  mandatory: (query: MandatoryFeeStatisticsQuery) =>
    [...statisticsKeys.all, 'mandatory', query] as const,
  contributions: (query: ContributionStatisticsQuery) =>
    [...statisticsKeys.all, 'contributions', query] as const,
}

export function useMandatoryFeeStatistics(query: MandatoryFeeStatisticsQuery, enabled = true) {
  return useQuery({
    queryKey: statisticsKeys.mandatory(query),
    queryFn: () => getMandatoryFeeStatistics(query),
    enabled,
  })
}

export function useContributionStatistics(query: ContributionStatisticsQuery, enabled = true) {
  return useQuery({
    queryKey: statisticsKeys.contributions(query),
    queryFn: () => getContributionStatistics(query),
    enabled,
  })
}
