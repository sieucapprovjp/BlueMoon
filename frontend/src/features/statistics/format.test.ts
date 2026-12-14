import { describe, expect, it } from 'vitest'
import { formatRate } from '@/lib/format/number'
import { barWidth, defaultYearRange } from './format'

describe('statistics format', () => {
  it('formats rates as Vietnamese percentages and tolerates a missing rate', () => {
    expect(formatRate(0.875)).toBe('87,5%')
    expect(formatRate(1)).toBe('100%')
    expect(formatRate(0)).toBe('0%')
    expect(formatRate(null)).toBe('—')
    expect(formatRate(undefined)).toBe('—')
  })

  it('clamps the bar width', () => {
    expect(barWidth(0.333)).toBe(33)
    expect(barWidth(1.4)).toBe(100)
    expect(barWidth(-1)).toBe(0)
    expect(barWidth(null)).toBe(0)
  })

  it('defaults to the whole calendar year in first-of-month dates', () => {
    expect(defaultYearRange(2027)).toEqual({ monthFrom: '2027-01-01', monthTo: '2027-12-01' })
  })
})
