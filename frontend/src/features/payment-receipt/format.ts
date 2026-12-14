import { FEE_CODE_LABELS } from '@/features/fee-rate/format'
import { PARKING_FEE_LABELS } from '@/features/parking-fee/format'
import { UTILITY_TYPE_LABELS } from '@/features/utility-charge/format'
import type { ChargeFamily, PaymentMethod, ReceiptStatus } from './types/paymentReceipt'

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

export const FAMILY_LABELS: Record<ChargeFamily, string> = {
  MANDATORY: 'Phí bắt buộc (dịch vụ, quản lý)',
  PARKING: 'Phí gửi xe',
  UTILITY: 'Phí tiện ích (điện, nước, internet)',
}

export const FAMILY_OPTIONS: { id: ChargeFamily; label: string }[] = [
  { id: 'MANDATORY', label: FAMILY_LABELS.MANDATORY },
  { id: 'PARKING', label: FAMILY_LABELS.PARKING },
  { id: 'UTILITY', label: FAMILY_LABELS.UTILITY },
]

/** Readable name of what a receipt line paid, whichever charge family it belongs to. */
export function chargeCodeLabel(family: ChargeFamily, code: string): string {
  const labels: Record<string, string> =
    family === 'PARKING'
      ? PARKING_FEE_LABELS
      : family === 'UTILITY'
        ? UTILITY_TYPE_LABELS
        : FEE_CODE_LABELS
  return labels[code] ?? code
}
