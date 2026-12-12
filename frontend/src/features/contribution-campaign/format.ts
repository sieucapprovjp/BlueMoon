import type { CampaignStatus } from './types/campaign'

export const STATUS_LABELS: Record<CampaignStatus, string> = {
  DRAFT: 'Bản nháp',
  ACTIVE: 'Đang diễn ra',
  CLOSED: 'Đã đóng',
  CANCELLED: 'Đã hủy',
}

export const STATUS_COLORS: Record<CampaignStatus, 'default' | 'success' | 'warning'> = {
  DRAFT: 'default',
  ACTIVE: 'success',
  CLOSED: 'default',
  CANCELLED: 'warning',
}

export const STATUS_FILTER_OPTIONS: { id: 'ALL' | CampaignStatus; label: string }[] = [
  { id: 'ALL', label: 'Tất cả trạng thái' },
  { id: 'DRAFT', label: STATUS_LABELS.DRAFT },
  { id: 'ACTIVE', label: STATUS_LABELS.ACTIVE },
  { id: 'CLOSED', label: STATUS_LABELS.CLOSED },
  { id: 'CANCELLED', label: STATUS_LABELS.CANCELLED },
]

const VND = new Intl.NumberFormat('vi-VN')

export function formatVnd(value: number | undefined): string {
  if (value === undefined) return '—'
  return `${VND.format(value)} đ`
}

/** Formats `YYYY-MM-DD` as `DD/MM/YYYY` without a timezone-sensitive Date. */
export function formatDate(value: string | undefined): string {
  if (!value) return '—'
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value)
  return match ? `${match[3]}/${match[2]}/${match[1]}` : value
}
