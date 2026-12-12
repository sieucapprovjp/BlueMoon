import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { closeFeeRate, createFeeRate, getFeeRate, listFeeRates } from '../api/feeRates'
import type { FeeRateCloseRequest, FeeRateListQuery, FeeRateRequest } from '../types/feeRate'

export const feeRateKeys = {
  all: ['fee-rate'] as const,
  lists: () => [...feeRateKeys.all, 'list'] as const,
  list: (query: FeeRateListQuery) => [...feeRateKeys.lists(), query] as const,
  detail: (id: string) => [...feeRateKeys.all, 'detail', id] as const,
}

export function useFeeRateList(query: FeeRateListQuery) {
  return useQuery({
    queryKey: feeRateKeys.list(query),
    queryFn: () => listFeeRates(query),
  })
}

export function useFeeRate(id: string | undefined) {
  return useQuery({
    queryKey: feeRateKeys.detail(id ?? ''),
    queryFn: () => getFeeRate(id ?? ''),
    enabled: Boolean(id),
  })
}

export function useCreateFeeRate() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: FeeRateRequest) => createFeeRate(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: feeRateKeys.lists() }),
  })
}

export function useCloseFeeRate(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: FeeRateCloseRequest) => closeFeeRate(id, body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: feeRateKeys.lists() }),
  })
}
