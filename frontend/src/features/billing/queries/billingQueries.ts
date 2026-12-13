import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  confirmBillingCycle,
  listBillingCycles,
  listMandatoryCharges,
  previewBillingCycle,
} from '../api/billing'
import type {
  BillingConfirmRequest,
  BillingCycleListQuery,
  MandatoryChargeListQuery,
} from '../types/billing'

export const billingKeys = {
  all: ['billing'] as const,
  cycles: (query: BillingCycleListQuery) => [...billingKeys.all, 'cycles', query] as const,
  preview: (month: string) => [...billingKeys.all, 'preview', month] as const,
  charges: (query: MandatoryChargeListQuery) => [...billingKeys.all, 'charges', query] as const,
}

export function useBillingCycles(query: BillingCycleListQuery) {
  return useQuery({
    queryKey: billingKeys.cycles(query),
    queryFn: () => listBillingCycles(query),
  })
}

/** The preview is computed and never persisted; fetch it only for a valid month. */
export function useBillingPreview(month: string | undefined) {
  return useQuery({
    queryKey: billingKeys.preview(month ?? ''),
    queryFn: () => previewBillingCycle(month ?? ''),
    enabled: Boolean(month),
    staleTime: 0,
    gcTime: 0,
  })
}

export function useMandatoryCharges(query: MandatoryChargeListQuery, enabled = true) {
  return useQuery({
    queryKey: billingKeys.charges(query),
    queryFn: () => listMandatoryCharges(query),
    enabled,
  })
}

export function useConfirmBillingCycle() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: BillingConfirmRequest) => confirmBillingCycle(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: billingKeys.all }),
  })
}
