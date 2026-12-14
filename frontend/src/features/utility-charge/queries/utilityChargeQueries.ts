import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  createUtilityNotice,
  getUtilityNotice,
  listUtilityCharges,
  listUtilityNotices,
  replaceUtilityNotice,
  voidUtilityNotice,
} from '../api/utilityCharge'
import type {
  UtilityChargeListQuery,
  UtilityNoticeListQuery,
  UtilityNoticeReplaceRequest,
  UtilityNoticeRequest,
} from '../types/utilityCharge'

export const utilityKeys = {
  all: ['utility-charge'] as const,
  notices: (query: UtilityNoticeListQuery) => [...utilityKeys.all, 'notices', query] as const,
  notice: (id: string) => [...utilityKeys.all, 'notice', id] as const,
  charges: (query: UtilityChargeListQuery) => [...utilityKeys.all, 'charges', query] as const,
}

export function useUtilityNotices(query: UtilityNoticeListQuery) {
  return useQuery({
    queryKey: utilityKeys.notices(query),
    queryFn: () => listUtilityNotices(query),
  })
}

export function useUtilityNotice(id: string | undefined) {
  return useQuery({
    queryKey: utilityKeys.notice(id ?? ''),
    queryFn: () => getUtilityNotice(id ?? ''),
    enabled: Boolean(id),
  })
}

export function useUtilityCharges(query: UtilityChargeListQuery, enabled = true) {
  return useQuery({
    queryKey: utilityKeys.charges(query),
    queryFn: () => listUtilityCharges(query),
    enabled,
  })
}

export function useCreateUtilityNotice() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: UtilityNoticeRequest) => createUtilityNotice(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: utilityKeys.all }),
  })
}

export function useVoidUtilityNotice(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (reason: string) => voidUtilityNotice(id, reason),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: utilityKeys.all }),
  })
}

export function useReplaceUtilityNotice(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: UtilityNoticeReplaceRequest) => replaceUtilityNotice(id, body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: utilityKeys.all }),
  })
}
