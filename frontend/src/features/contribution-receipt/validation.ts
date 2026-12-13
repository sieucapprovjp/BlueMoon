import type { PaymentMethod } from '@/features/payment-receipt/types/paymentReceipt'
import type { ContributionReceiptRequest } from './types/contributionReceipt'

export interface ContributionFormValues {
  campaignId: string
  householdId: string
  amount?: number
  paymentMethod: PaymentMethod
  paymentReference: string
  payerName: string
  payerPersonId: string
  note: string
}

export type ContributionFormErrors = Partial<
  Record<'campaignId' | 'householdId' | 'amount' | 'payerName' | 'paymentReference', string>
>

export const EMPTY_CONTRIBUTION_FORM: ContributionFormValues = {
  campaignId: '',
  householdId: '',
  amount: undefined,
  paymentMethod: 'CASH',
  paymentReference: '',
  payerName: '',
  payerPersonId: '',
  note: '',
}

export function validateContribution(values: ContributionFormValues): ContributionFormErrors {
  const errors: ContributionFormErrors = {}
  if (!values.campaignId) errors.campaignId = 'Chọn đợt ủng hộ.'
  if (!values.householdId) errors.householdId = 'Chọn hộ gia đình đóng góp.'
  if (values.amount === undefined || !Number.isInteger(values.amount) || values.amount < 1) {
    errors.amount = 'Số tiền phải là số nguyên VND lớn hơn 0.'
  }
  if (!values.payerName.trim()) errors.payerName = 'Nhập tên người nộp.'
  if (values.paymentReference.length > 128) {
    errors.paymentReference = 'Mã tham chiếu tối đa 128 ký tự.'
  }
  return errors
}

export function toContributionRequest(values: ContributionFormValues): ContributionReceiptRequest {
  const reference = values.paymentReference.trim()
  const note = values.note.trim()
  return {
    campaignId: values.campaignId,
    householdId: values.householdId,
    amount: values.amount ?? 0,
    paymentMethod: values.paymentMethod,
    payerName: values.payerName.trim(),
    ...(reference ? { paymentReference: reference } : {}),
    ...(values.payerPersonId ? { payerPersonId: values.payerPersonId } : {}),
    ...(note ? { note } : {}),
  }
}
