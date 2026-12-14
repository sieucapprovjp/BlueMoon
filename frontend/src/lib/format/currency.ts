const VND = new Intl.NumberFormat('vi-VN')

export function formatVnd(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—'
  return `${VND.format(value)} đ`
}
