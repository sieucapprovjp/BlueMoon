import { describe, expect, it } from 'vitest'
import { currentYearToDateRange } from './yearToDate'

describe('currentYearToDateRange', () => {
  it('uses the building timezone and includes the current month and date', () => {
    expect(currentYearToDateRange(new Date('2026-03-31T17:30:00Z'))).toEqual({
      monthFrom: '2026-01-01',
      monthTo: '2026-04-01',
      paidFrom: '2026-01-01',
      paidTo: '2026-04-01',
    })
  })
})
