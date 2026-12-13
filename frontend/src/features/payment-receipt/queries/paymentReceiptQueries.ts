import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { billingKeys } from '@/features/billing/queries/billingQueries'
import { statisticsKeys } from '@/features/statistics/queries/statisticsQueries'
import {
  createPaymentReceipt,
  listPaymentReceipts,
  reversePaymentReceipt,
} from '../api/paymentReceipts'
import type {
  PaymentReceiptListQuery,
  PaymentReceiptRequest,
  ReceiptReverseRequest,
} from '../types/paymentReceipt'

export const paymentReceiptKeys = {
  all: ['payment-receipt'] as const,
  list: (query: PaymentReceiptListQuery) => [...paymentReceiptKeys.all, 'list', query] as const,
}

export function usePaymentReceipts(query: PaymentReceiptListQuery) {
  return useQuery({
    queryKey: paymentReceiptKeys.list(query),
    queryFn: () => listPaymentReceipts(query),
  })
}

/** Receipts change charge balances and statistics, so every dependent cache is refreshed. */
function useInvalidateCollection() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: paymentReceiptKeys.all }),
      queryClient.invalidateQueries({ queryKey: billingKeys.all }),
      queryClient.invalidateQueries({ queryKey: statisticsKeys.all }),
    ])
}

export function useCreatePaymentReceipt() {
  const invalidate = useInvalidateCollection()
  return useMutation({
    mutationFn: (body: PaymentReceiptRequest) => createPaymentReceipt(body),
    onSuccess: invalidate,
  })
}

export function useReversePaymentReceipt(id: string) {
  const invalidate = useInvalidateCollection()
  return useMutation({
    mutationFn: (body: ReceiptReverseRequest) => reversePaymentReceipt(id, body),
    onSuccess: invalidate,
  })
}
