import type { PaymentMethod, ReceiptStatus } from './types/paymentReceipt'

export const METHOD_LABELS: Record<PaymentMethod, string> = {
  CASH: 'Tiền mặt',
  BANK_TRANSFER: 'Chuyển khoản',
}

export const METHOD_OPTIONS: { id: PaymentMethod; label: string }[] = [
  { id: 'CASH', label: METHOD_LABELS.CASH },
  { id: 'BANK_TRANSFER', label: METHOD_LABELS.BANK_TRANSFER },
]

export const RECEIPT_STATUS_LABELS: Record<ReceiptStatus, string> = {
  EFFECTIVE: 'Hiệu lực',
  REVERSED: 'Đã hoàn tác',
}

export function formatDateTime(value: string): string {
  return new Date(value).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })
}
