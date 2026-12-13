import { apiClient } from '@/lib/api/client'
import type {
  PaymentReceipt,
  PaymentReceiptListQuery,
  PaymentReceiptListResponse,
  PaymentReceiptRequest,
  ReceiptReverseRequest,
} from '../types/paymentReceipt'

const BASE_PATH = '/api/v1/payment-receipts'

export async function listPaymentReceipts(
  query: PaymentReceiptListQuery,
): Promise<PaymentReceiptListResponse> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'paidAt,desc',
  }
  if (query.receiptNumber) params.receiptNumber = query.receiptNumber
  if (query.paymentMethod) params.paymentMethod = query.paymentMethod
  if (query.status) params.status = query.status
  if (query.paidFrom) params.paidFrom = query.paidFrom
  if (query.paidTo) params.paidTo = query.paidTo
  const response = await apiClient.get<PaymentReceiptListResponse>(BASE_PATH, { params })
  return response.data
}

export async function createPaymentReceipt(body: PaymentReceiptRequest): Promise<PaymentReceipt> {
  const response = await apiClient.post<PaymentReceipt>(BASE_PATH, body)
  return response.data
}

export async function reversePaymentReceipt(
  id: string,
  body: ReceiptReverseRequest,
): Promise<PaymentReceipt> {
  const response = await apiClient.post<PaymentReceipt>(`${BASE_PATH}/${id}/reverse`, body)
  return response.data
}
