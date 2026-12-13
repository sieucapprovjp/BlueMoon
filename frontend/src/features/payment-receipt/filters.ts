import type { PaymentMethod, PaymentReceiptListQuery, ReceiptStatus } from './types/paymentReceipt'

export interface ReceiptFilters {
  receiptNumber: string
  paymentMethod: '' | PaymentMethod
  status: '' | ReceiptStatus
  paidFrom: string
  paidTo: string
}

export const EMPTY_RECEIPT_FILTERS: ReceiptFilters = {
  receiptNumber: '',
  paymentMethod: '',
  status: '',
  paidFrom: '',
  paidTo: '',
}

export function validateReceiptFilters(filters: ReceiptFilters): { paidTo?: string } {
  if (filters.paidFrom && filters.paidTo && filters.paidFrom > filters.paidTo) {
    return { paidTo: 'Ngày kết thúc phải sau hoặc bằng ngày bắt đầu.' }
  }
  return {}
}

export function hasActiveReceiptFilters(filters: ReceiptFilters): boolean {
  return Object.values(filters).some(Boolean)
}

export function toReceiptListQuery(
  filters: ReceiptFilters,
  page: number,
  size: number,
): PaymentReceiptListQuery {
  const number = filters.receiptNumber.trim()
  return {
    page,
    size,
    sort: 'paidAt,desc',
    ...(number ? { receiptNumber: number } : {}),
    ...(filters.paymentMethod ? { paymentMethod: filters.paymentMethod } : {}),
    ...(filters.status ? { status: filters.status } : {}),
    ...(filters.paidFrom ? { paidFrom: filters.paidFrom } : {}),
    ...(filters.paidTo ? { paidTo: filters.paidTo } : {}),
  }
}
