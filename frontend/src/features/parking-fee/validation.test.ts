import { describe, expect, it } from 'vitest'
import {
  EMPTY_PARKING_RATE_FORM,
  toParkingRateRequest,
  validateConfirmMonth,
  validateParkingRate,
  type ParkingRateFormValues,
} from './validation'

function form(overrides: Partial<ParkingRateFormValues> = {}): ParkingRateFormValues {
  return {
    ...EMPTY_PARKING_RATE_FORM,
    feeCode: 'MOTORCYCLE_PARKING',
    rate: 70000,
    effectiveFrom: '2027-01-01',
    ...overrides,
  }
}

describe('validateParkingRate', () => {
  it('accepts an open-ended and a bounded rate', () => {
    expect(validateParkingRate(form())).toEqual({})
    expect(validateParkingRate(form({ effectiveTo: '2027-07-01' }))).toEqual({})
  })

  it('does not hardcode any price; any positive whole VND is accepted', () => {
    expect(validateParkingRate(form({ rate: 1 }))).toEqual({})
    expect(validateParkingRate(form({ feeCode: 'CAR_PARKING', rate: 999999 }))).toEqual({})
  })

  it('requires a type, a positive whole price, and first-of-month dates', () => {
    const errors = validateParkingRate(EMPTY_PARKING_RATE_FORM)
    expect(Object.keys(errors).sort()).toEqual(['effectiveFrom', 'feeCode', 'rate'])
    expect(validateParkingRate(form({ rate: 0 })).rate).toBeTruthy()
    expect(validateParkingRate(form({ rate: 70000.5 })).rate).toBeTruthy()
    expect(validateParkingRate(form({ effectiveFrom: '2027-01-15' })).effectiveFrom).toBeTruthy()
  })

  it('requires the end month to follow the start month', () => {
    expect(validateParkingRate(form({ effectiveTo: '2027-01-01' })).effectiveTo).toBeTruthy()
    expect(validateParkingRate(form({ effectiveTo: '2027-03-10' })).effectiveTo).toBeTruthy()
  })
})

describe('toParkingRateRequest', () => {
  it('omits an empty end month', () => {
    expect(toParkingRateRequest(form())).toEqual({
      feeCode: 'MOTORCYCLE_PARKING',
      rateVndPerVehicle: 70000,
      effectiveFrom: '2027-01-01',
    })
    expect(toParkingRateRequest(form({ effectiveTo: '2027-07-01' })).effectiveTo).toBe('2027-07-01')
  })
})

describe('validateConfirmMonth', () => {
  it('requires the first day of a month', () => {
    expect(validateConfirmMonth('')).toBeTruthy()
    expect(validateConfirmMonth('2027-01-02')).toBeTruthy()
    expect(validateConfirmMonth('2027-01-01')).toBeUndefined()
  })
})
