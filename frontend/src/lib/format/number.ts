const AREA = new Intl.NumberFormat('vi-VN', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
})

const PERCENT = new Intl.NumberFormat('vi-VN', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
})

export function formatArea(value: number): string {
  return `${AREA.format(value)} m²`
}

/** 0.875 -> "87,5%"; a null rate means nothing was due. */
export function formatRate(rate: number | null | undefined): string {
  if (rate === null || rate === undefined) return '—'
  return `${PERCENT.format(rate * 100)}%`
}
