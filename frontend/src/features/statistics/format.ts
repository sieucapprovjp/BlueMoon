const PERCENT = new Intl.NumberFormat('vi-VN', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
})

/** 0.875 -> "87,5%"; a null rate means nothing was due. */
export function formatRate(rate: number | null | undefined): string {
  if (rate === null || rate === undefined) return '—'
  return `${PERCENT.format(rate * 100)}%`
}

/** Width of the progress bar as a clamped whole percentage. */
export function barWidth(rate: number | null | undefined): number {
  if (rate === null || rate === undefined) return 0
  return Math.min(100, Math.max(0, Math.round(rate * 100)))
}

/** Default dashboard range: January through December of the given year. */
export function defaultYearRange(year: number): { monthFrom: string; monthTo: string } {
  return { monthFrom: `${year}-01-01`, monthTo: `${year}-12-01` }
}
