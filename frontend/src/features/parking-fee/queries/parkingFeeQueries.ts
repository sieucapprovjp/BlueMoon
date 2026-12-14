import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  closeParkingRate,
  confirmParkingCharges,
  createParkingRate,
  listParkingCharges,
  listParkingRates,
  previewParkingCharges,
  replaceParkingCharge,
  voidParkingCharge,
} from '../api/parkingFee'
import type {
  ParkingChargeListQuery,
  ParkingRateCloseRequest,
  ParkingRateListQuery,
  ParkingRateRequest,
} from '../types/parkingFee'

export const parkingFeeKeys = {
  all: ['parking-fee'] as const,
  rates: (query: ParkingRateListQuery) => [...parkingFeeKeys.all, 'rates', query] as const,
  preview: (month: string) => [...parkingFeeKeys.all, 'preview', month] as const,
  charges: (query: ParkingChargeListQuery) => [...parkingFeeKeys.all, 'charges', query] as const,
}

export function useParkingRates(query: ParkingRateListQuery) {
  return useQuery({
    queryKey: parkingFeeKeys.rates(query),
    queryFn: () => listParkingRates(query),
  })
}

export function useCreateParkingRate() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: ParkingRateRequest) => createParkingRate(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: parkingFeeKeys.all }),
  })
}

export function useCloseParkingRate(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: ParkingRateCloseRequest) => closeParkingRate(id, body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: parkingFeeKeys.all }),
  })
}

/** The preview is computed and never persisted; fetch it only for a valid month. */
export function useParkingPreview(month: string | undefined) {
  return useQuery({
    queryKey: parkingFeeKeys.preview(month ?? ''),
    queryFn: () => previewParkingCharges(month ?? ''),
    enabled: Boolean(month),
    staleTime: 0,
    gcTime: 0,
    retry: false,
  })
}

export function useParkingCharges(query: ParkingChargeListQuery, enabled = true) {
  return useQuery({
    queryKey: parkingFeeKeys.charges(query),
    queryFn: () => listParkingCharges(query),
    enabled,
  })
}

export function useConfirmParkingCharges() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (month: string) => confirmParkingCharges(month),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: parkingFeeKeys.all }),
  })
}

export function useVoidParkingCharge(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (reason: string) => voidParkingCharge(id, reason),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: parkingFeeKeys.all }),
  })
}

export function useReplaceParkingCharge(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (reason: string) => replaceParkingCharge(id, reason),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: parkingFeeKeys.all }),
  })
}
