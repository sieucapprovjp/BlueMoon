import type { ChargeLifecycleStatus, PaymentStatus } from './types/billing'

export const PAYMENT_STATUS_LABELS: Record<PaymentStatus, string> = {
  UNPAID: 'Chưa thu',
  PARTIALLY_PAID: 'Thu một phần',
  PAID: 'Đã thu đủ',
  OVERDUE: 'Quá hạn',
}

export const PAYMENT_STATUS_COLORS: Record<
  PaymentStatus,
  'default' | 'success' | 'warning' | 'danger'
> = {
  UNPAID: 'default',
  PARTIALLY_PAID: 'warning',
  PAID: 'success',
  OVERDUE: 'danger',
}

export const LIFECYCLE_LABELS: Record<ChargeLifecycleStatus, string> = {
  ACTIVE: 'Hiệu lực',
  VOID: 'Đã hủy',
}

export const WARNING_LABELS: Record<string, string> = {
  APARTMENT_WITHOUT_OWNER: 'Căn hộ chưa có chủ sở hữu vào ngày đầu tháng',
}

const AREA = new Intl.NumberFormat('vi-VN', { minimumFractionDigits: 0, maximumFractionDigits: 2 })

export function formatArea(value: number): string {
  return `${AREA.format(value)} m²`
}
