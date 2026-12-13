import { apiClient } from '@/lib/api/client'
import type { ReceiptReverseRequest } from '@/features/payment-receipt/types/paymentReceipt'
import type {
  ContributionReceipt,
  ContributionReceiptListQuery,
  ContributionReceiptListResponse,
  ContributionReceiptRequest,
} from '../types/contributionReceipt'

const BASE_PATH = '/api/v1/contribution-receipts'

export async function listContributionReceipts(
  query: ContributionReceiptListQuery,
): Promise<ContributionReceiptListResponse> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'paidAt,desc',
  }
  if (query.receiptNumber) params.receiptNumber = query.receiptNumber
  if (query.campaignId) params.campaignId = query.campaignId
  if (query.householdId) params.householdId = query.householdId
  if (query.paymentMethod) params.paymentMethod = query.paymentMethod
  if (query.status) params.status = query.status
  if (query.paidFrom) params.paidFrom = query.paidFrom
  if (query.paidTo) params.paidTo = query.paidTo
  const response = await apiClient.get<ContributionReceiptListResponse>(BASE_PATH, { params })
  return response.data
}

export async function createContributionReceipt(
  body: ContributionReceiptRequest,
): Promise<ContributionReceipt> {
  const response = await apiClient.post<ContributionReceipt>(BASE_PATH, body)
  return response.data
}

export async function reverseContributionReceipt(
  id: string,
  body: ReceiptReverseRequest,
): Promise<ContributionReceipt> {
  const response = await apiClient.post<ContributionReceipt>(`${BASE_PATH}/${id}/reverse`, body)
  return response.data
}
