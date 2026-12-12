import { describe, expect, it } from 'vitest'
import { validateCloseMonth, validateFeeRate, type FeeRateFormValues } from './validation'

const VALID: FeeRateFormValues = {
  feeCode: 'SERVICE_FEE',
  rate: 8500,
  effectiveFrom: '2027-01-01',
  effectiveTo: '',
}

describe('fee rate validation', () => {
  it('accepts valid service and management rates', () => {
    expect(validateFeeRate(VALID)).toEqual({})
    expect(validateFeeRate({ ...VALID, feeCode: 'MANAGEMENT_FEE', rate: 7000 })).toEqual({})
    expect(validateFeeRate({ ...VALID, rate: 2500 })).toEqual({})
    expect(validateFeeRate({ ...VALID, rate: 16500 })).toEqual({})
    expect(validateFeeRate({ ...VALID, effectiveTo: '2027-07-01' })).toEqual({})
  })

  it('enforces the approved rate ranges per fee type', () => {
    expect(validateFeeRate({ ...VALID, rate: 2499 }).rate).toBeDefined()
    expect(validateFeeRate({ ...VALID, rate: 16501 }).rate).toBeDefined()
    expect(validateFeeRate({ ...VALID, feeCode: 'MANAGEMENT_FEE', rate: 6999 }).rate).toBeDefined()
    expect(validateFeeRate({ ...VALID, rate: 8500.5 }).rate).toBeDefined()
    expect(validateFeeRate({ ...VALID, feeCode: '' }).feeCode).toBeDefined()
  })

  it('requires month boundaries and an ordered period', () => {
    expect(validateFeeRate({ ...VALID, effectiveFrom: '2027-01-15' }).effectiveFrom).toBeDefined()
    expect(validateFeeRate({ ...VALID, effectiveFrom: '2027-02-30' }).effectiveFrom).toBeDefined()
    expect(validateFeeRate({ ...VALID, effectiveTo: '2027-07-15' }).effectiveTo).toBeDefined()
    expect(
      validateFeeRate({ ...VALID, effectiveFrom: '2027-07-01', effectiveTo: '2027-07-01' })
        .effectiveTo,
    ).toBeDefined()
  })

  it('validates the close month against the start month', () => {
    expect(validateCloseMonth('2027-07-01', '2027-01-01')).toBeUndefined()
    expect(validateCloseMonth('2027-01-01', '2027-01-01')).toBeDefined()
    expect(validateCloseMonth('2027-07-15', '2027-01-01')).toBeDefined()
    expect(validateCloseMonth('', '2027-01-01')).toBeDefined()
  })
})
