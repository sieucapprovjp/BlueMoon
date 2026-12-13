import { describe, expect, it } from 'vitest'
import { validateDueDate, validateMonth } from './validation'

describe('billing validation', () => {
  it('requires the first day of a month', () => {
    expect(validateMonth('')).toBeTruthy()
    expect(validateMonth('2027-01-15')).toBeTruthy()
    expect(validateMonth('2027-02-30')).toBeTruthy()
    expect(validateMonth('2027-01-01')).toBeUndefined()
  })

  it('rejects a due date before the billed month', () => {
    expect(validateDueDate('', '2027-01-01')).toBeTruthy()
    expect(validateDueDate('2026-12-31', '2027-01-01')).toBeTruthy()
    expect(validateDueDate('2027-01-01', '2027-01-01')).toBeUndefined()
    expect(validateDueDate('2027-01-15', '2027-01-01')).toBeUndefined()
  })
})
