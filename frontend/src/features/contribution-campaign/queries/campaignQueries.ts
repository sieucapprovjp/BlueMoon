import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  activateCampaign,
  cancelCampaign,
  closeCampaign,
  createCampaign,
  getCampaign,
  listCampaigns,
  updateCampaign,
} from '../api/campaigns'
import type { CampaignListQuery, CampaignRequest } from '../types/campaign'

export const campaignKeys = {
  all: ['contribution-campaign'] as const,
  lists: () => [...campaignKeys.all, 'list'] as const,
  list: (query: CampaignListQuery) => [...campaignKeys.lists(), query] as const,
  detail: (id: string) => [...campaignKeys.all, 'detail', id] as const,
}

export function useCampaignList(query: CampaignListQuery) {
  return useQuery({
    queryKey: campaignKeys.list(query),
    queryFn: () => listCampaigns(query),
  })
}

export function useCampaign(id: string | undefined) {
  return useQuery({
    queryKey: campaignKeys.detail(id ?? ''),
    queryFn: () => getCampaign(id ?? ''),
    enabled: Boolean(id),
  })
}

function useInvalidateCampaigns() {
  const queryClient = useQueryClient()
  return () => {
    void queryClient.invalidateQueries({ queryKey: campaignKeys.lists() })
    void queryClient.invalidateQueries({ queryKey: campaignKeys.all })
  }
}

export function useCreateCampaign() {
  const invalidate = useInvalidateCampaigns()
  return useMutation({
    mutationFn: (body: CampaignRequest) => createCampaign(body),
    onSuccess: () => invalidate(),
  })
}

export function useUpdateCampaign(id: string) {
  const invalidate = useInvalidateCampaigns()
  return useMutation({
    mutationFn: (body: CampaignRequest) => updateCampaign(id, body),
    onSuccess: () => invalidate(),
  })
}

export function useActivateCampaign() {
  const invalidate = useInvalidateCampaigns()
  return useMutation({
    mutationFn: (id: string) => activateCampaign(id),
    onSuccess: () => invalidate(),
  })
}

export function useCloseCampaign() {
  const invalidate = useInvalidateCampaigns()
  return useMutation({
    mutationFn: (id: string) => closeCampaign(id),
    onSuccess: () => invalidate(),
  })
}

export function useCancelCampaign() {
  const invalidate = useInvalidateCampaigns()
  return useMutation({
    mutationFn: (id: string) => cancelCampaign(id),
    onSuccess: () => invalidate(),
  })
}
