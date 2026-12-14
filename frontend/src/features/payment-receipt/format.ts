import { FEE_CODE_LABELS } from '@/features/fee-rate/format'
import { PARKING_FEE_LABELS } from '@/features/parking-fee/format'
import { UTILITY_TYPE_LABELS } from '@/features/utility-charge/format'
import type {
  ChargeFamily,
  PaymentAllocation,
  PaymentMethod,
  ReceiptStatus,
} from './types/paymentReceipt'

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
export function allocationLabel(line: PaymentAllocation): string {
  if (line.chargeFamily === 'PARKING') {
    return line.vehicleFeeCode ? PARKING_FEE_LABELS[line.vehicleFeeCode] : 'Phí gửi xe'
  }
  if (line.chargeFamily === 'UTILITY') {
    const type = line.utilityType ? UTILITY_TYPE_LABELS[line.utilityType] : 'Tiện ích'
    return line.provider ? `${type} (${line.provider})` : type
  }
  return line.feeCode ? FEE_CODE_LABELS[line.feeCode] : 'Phí bắt buộc'
}
