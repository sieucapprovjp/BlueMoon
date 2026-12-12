import type { Household } from './types/household'

export const HOUSEHOLD_STATUS_LABELS = { ACTIVE: 'Đang hoạt động', CLOSED: 'Đã đóng' } as const

/** Short label for pickers: current head and apartment, falling back to a recognizable id prefix. */
export function householdLabel(household: Household): string {
  const head = household.currentHead?.fullName ?? 'Chưa có chủ hộ'
  const apartment = household.currentOccupancy?.apartmentCode ?? 'chưa gán căn hộ'
  const closed = household.status === 'CLOSED' ? ' (đã đóng)' : ''
  return `${head} · ${apartment}${closed}`
}
