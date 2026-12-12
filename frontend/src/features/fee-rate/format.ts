import type { FeeCode } from './types/feeRate'

export const FEE_CODE_LABELS: Record<FeeCode, string> = {
  SERVICE_FEE: 'Phí dịch vụ',
  MANAGEMENT_FEE: 'Phí quản lý',
}

export const FEE_CODE_OPTIONS: { id: FeeCode; label: string }[] = [
  { id: 'SERVICE_FEE', label: FEE_CODE_LABELS.SERVICE_FEE },
  { id: 'MANAGEMENT_FEE', label: FEE_CODE_LABELS.MANAGEMENT_FEE },
]

const VND = new Intl.NumberFormat('vi-VN')

export function formatVnd(value: number): string {
  return `${VND.format(value)} đ`
}

export function formatMonth(value?: string): string {
  if (!value) return 'Không giới hạn'
  const [year, month] = value.split('-')
  return `${month}/${year}`
}

export function formatDate(value?: string): string {
  if (!value) return '—'
  const [year, month, day] = value.split('-')
  return `${day}/${month}/${year}`
}
