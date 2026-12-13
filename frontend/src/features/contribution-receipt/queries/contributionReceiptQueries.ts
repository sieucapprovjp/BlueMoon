import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { campaignKeys } from '@/features/contribution-campaign/queries/campaignQueries'
import type { ReceiptReverseRequest } from '@/features/payment-receipt/types/paymentReceipt'
import { statisticsKeys } from '@/features/statistics/queries/statisticsQueries'
import {
  createContributionReceipt,
  listContributionReceipts,
  reverseContributionReceipt,
} from '../api/contributionReceipts'
import type {
  ContributionReceiptListQuery,
  ContributionReceiptRequest,
} from '../types/contributionReceipt'

export const contributionReceiptKeys = {
  all: ['contribution-receipt'] as const,
  list: (query: ContributionReceiptListQuery) =>
    [...contributionReceiptKeys.all, 'list', query] as const,
}

export function useContributionReceipts(query: ContributionReceiptListQuery) {
  return useQuery({
    queryKey: contributionReceiptKeys.list(query),
    queryFn: () => listContributionReceipts(query),
  })
}

function useInvalidateContributions() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: contributionReceiptKeys.all }),
      queryClient.invalidateQueries({ queryKey: statisticsKeys.all }),
      queryClient.invalidateQueries({ queryKey: campaignKeys.all }),
    ])
}

export function useCreateContributionReceipt() {
  const invalidate = useInvalidateContributions()
  return useMutation({
    mutationFn: (body: ContributionReceiptRequest) => createContributionReceipt(body),
    onSuccess: invalidate,
  })
}

export function useReverseContributionReceipt(id: string) {
  const invalidate = useInvalidateContributions()
  return useMutation({
    mutationFn: (body: ReceiptReverseRequest) => reverseContributionReceipt(id, body),
    onSuccess: invalidate,
  })
}
