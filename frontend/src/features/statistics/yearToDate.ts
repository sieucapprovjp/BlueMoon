import { businessToday } from '@/lib/format/date'

export interface YearToDateRange {
  monthFrom: string
  monthTo: string
  paidFrom: string
  paidTo: string
}

export function currentYearToDateRange(now = new Date()): YearToDateRange {
  const today = businessToday(now)
  const [year, month] = today.split('-')
  const from = `${year}-01-01`

  return {
    monthFrom: from,
    monthTo: `${year}-${month}-01`,
    paidFrom: from,
    paidTo: today,
  }
}
