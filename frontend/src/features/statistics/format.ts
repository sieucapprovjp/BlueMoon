/** Width of the progress bar as a clamped whole percentage. */
export function barWidth(rate: number | null | undefined): number {
  if (rate === null || rate === undefined) return 0
  return Math.min(100, Math.max(0, Math.round(rate * 100)))
}

/** Default dashboard range: January through December of the given year. */
export function defaultYearRange(year: number): { monthFrom: string; monthTo: string } {
  return { monthFrom: `${year}-01-01`, monthTo: `${year}-12-01` }
}

export interface MonthRangeFilters {
  monthFrom: string
  monthTo: string
}

/** Field errors for a first-of-month range; shared by every statistics panel. */
export function validateMonthRange(
  filters: MonthRangeFilters,
  isFirstOfMonth: (value: string) => boolean,
): { monthFrom?: string; monthTo?: string } {
  const errors: { monthFrom?: string; monthTo?: string } = {}
  if (filters.monthFrom && !isFirstOfMonth(filters.monthFrom)) {
    errors.monthFrom = 'Chọn ngày đầu tiên của tháng.'
  }
  if (filters.monthTo && !isFirstOfMonth(filters.monthTo)) {
    errors.monthTo = 'Chọn ngày đầu tiên của tháng.'
  } else if (filters.monthFrom && filters.monthTo && filters.monthFrom > filters.monthTo) {
    errors.monthTo = 'Tháng kết thúc phải sau hoặc bằng tháng bắt đầu.'
  }
  return errors
}
