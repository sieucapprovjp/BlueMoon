import type { FeeCode } from './types/feeRate'

export const FEE_CODE_LABELS: Record<FeeCode, string> = {
  SERVICE_FEE: 'Phí dịch vụ',
  MANAGEMENT_FEE: 'Phí quản lý',
}

export const FEE_CODE_OPTIONS: { id: FeeCode; label: string }[] = [
  { id: 'SERVICE_FEE', label: FEE_CODE_LABELS.SERVICE_FEE },
  { id: 'MANAGEMENT_FEE', label: FEE_CODE_LABELS.MANAGEMENT_FEE },
]
