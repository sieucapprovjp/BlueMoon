import type {
  TemporaryRecordKind,
  TemporaryRecordStatus,
  TemporaryRecordStatusFilter,
} from './types/temporaryRecord'

export const KIND_COPY: Record<
  TemporaryRecordKind,
  {
    title: string
    noun: string
    description: string
    listPath: string
    newPath: string
    placeLabel: string
  }
> = {
  absence: {
    title: 'Tạm vắng',
    noun: 'khai báo tạm vắng',
    description: 'Khai báo, theo dõi và kết thúc các trường hợp cư dân tạm thời vắng mặt.',
    listPath: '/temporary-absences',
    newPath: '/temporary-absences/new',
    placeLabel: 'Nơi đến',
  },
  residence: {
    title: 'Tạm trú',
    noun: 'khai báo tạm trú',
    description: 'Khai báo, theo dõi và kết thúc các trường hợp cư dân tạm trú tại căn hộ.',
    listPath: '/temporary-residences',
    newPath: '/temporary-residences/new',
    placeLabel: 'Nơi ở trước đây',
  },
}

export const STATUS_LABELS: Record<TemporaryRecordStatus, string> = {
  REGISTERED: 'Đang hiệu lực',
  ENDED: 'Đã kết thúc',
  CANCELLED: 'Đã hủy',
}

export const STATUS_COLORS: Record<TemporaryRecordStatus, 'success' | 'default' | 'warning'> = {
  REGISTERED: 'success',
  ENDED: 'default',
  CANCELLED: 'warning',
}

export const STATUS_FILTER_OPTIONS: { id: TemporaryRecordStatusFilter; label: string }[] = [
  { id: 'ALL', label: 'Tất cả trạng thái' },
  { id: 'REGISTERED', label: STATUS_LABELS.REGISTERED },
  { id: 'ENDED', label: STATUS_LABELS.ENDED },
  { id: 'CANCELLED', label: STATUS_LABELS.CANCELLED },
]

/** Formats `YYYY-MM-DD` as `DD/MM/YYYY` without going through a timezone-sensitive Date. */
export function formatDate(value: string | undefined): string {
  if (!value) return '—'
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value)
  return match ? `${match[3]}/${match[2]}/${match[1]}` : value
}

export function formatTimestamp(value: string | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('vi-VN', {
    dateStyle: 'short',
    timeStyle: 'short',
    timeZone: 'Asia/Ho_Chi_Minh',
  }).format(date)
}
