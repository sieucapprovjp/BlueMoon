import { useQuery } from '@tanstack/react-query'
import {
  getContributionStatistics,
  getMandatoryFeeStatistics,
  getParkingFeeStatistics,
  getUtilityChargeStatistics,
} from '../api/statistics'
import type { ContributionStatisticsQuery, MandatoryFeeStatisticsQuery } from '../types/statistics'
import type { ParkingFeeStatisticsQuery, UtilityChargeStatisticsQuery } from '../types/v2Statistics'

export const statisticsKeys = {
  all: ['statistics'] as const,
  mandatory: (query: MandatoryFeeStatisticsQuery) =>
    [...statisticsKeys.all, 'mandatory', query] as const,
  contributions: (query: ContributionStatisticsQuery) =>
    [...statisticsKeys.all, 'contributions', query] as const,
  parking: (query: ParkingFeeStatisticsQuery) => [...statisticsKeys.all, 'parking', query] as const,
  utility: (query: UtilityChargeStatisticsQuery) =>
    [...statisticsKeys.all, 'utility', query] as const,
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

export function useParkingFeeStatistics(query: ParkingFeeStatisticsQuery, enabled = true) {
  return useQuery({
    queryKey: statisticsKeys.parking(query),
    queryFn: () => getParkingFeeStatistics(query),
    enabled,
  })
}

export function useUtilityChargeStatistics(query: UtilityChargeStatisticsQuery, enabled = true) {
  return useQuery({
    queryKey: statisticsKeys.utility(query),
    queryFn: () => getUtilityChargeStatistics(query),
    enabled,
  })
}
