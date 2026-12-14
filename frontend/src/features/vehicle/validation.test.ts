import { describe, expect, it } from 'vitest'
import {
  EMPTY_VEHICLE_FORM,
  normalizePlate,
  toRegisterRequest,
  toUpdateRequest,
  validateEndDate,
  validatePlate,
  validateVehicleEdit,
  validateVehicleForm,
  type VehicleFormValues,
} from './validation'

const TODAY = '2027-01-15'

function form(overrides: Partial<VehicleFormValues> = {}): VehicleFormValues {
  return {
    ...EMPTY_VEHICLE_FORM,
    plateNumber: '59A1-123.45',
    vehicleType: 'MOTORCYCLE',
    householdId: 'household-1',
    startDate: '2027-01-01',
    ...overrides,
  }
}

describe('normalizePlate', () => {
  it('trims, uppercases, and drops whitespace, hyphens, and dots like the server', () => {
    expect(normalizePlate('  59a1-123.45 ')).toBe('59A112345')
    expect(normalizePlate('30 f - 999.99')).toBe('30F99999')
  })
})

describe('validatePlate', () => {
  it('accepts 4 to 12 letters or digits after normalization', () => {
    expect(validatePlate('59A1-123.45')).toBeUndefined()
    expect(validatePlate('ABCD')).toBeUndefined()
    expect(validatePlate('A'.repeat(12))).toBeUndefined()
  })

  it('rejects blank, short, long, and non-alphanumeric plates', () => {
    expect(validatePlate('   ')).toBeTruthy()
    expect(validatePlate('A1-')).toBeTruthy()
    expect(validatePlate('A'.repeat(13))).toBeTruthy()
    expect(validatePlate('59A1/12345')).toBeTruthy()
    expect(validatePlate('59Á112345')).toBeTruthy()
  })
})

describe('validateVehicleForm', () => {
  it('accepts a complete registration that starts today or earlier', () => {
    expect(validateVehicleForm(form(), TODAY)).toEqual({})
    expect(validateVehicleForm(form({ startDate: TODAY }), TODAY)).toEqual({})
  })

  it('reports every missing field', () => {
    const errors = validateVehicleForm(EMPTY_VEHICLE_FORM, TODAY)
    expect(Object.keys(errors).sort()).toEqual([
      'householdId',
      'plateNumber',
      'startDate',
      'vehicleType',
    ])
  })

  it('rejects a start date in the future and an overlong description', () => {
    expect(validateVehicleForm(form({ startDate: '2027-01-16' }), TODAY).startDate).toBeTruthy()
    expect(
      validateVehicleForm(form({ description: 'x'.repeat(256) }), TODAY).description,
    ).toBeTruthy()
  })
})

describe('toRegisterRequest', () => {
  it('sends the normalized plate and omits a blank description', () => {
    expect(toRegisterRequest(form({ description: '  ' }))).toEqual({
      plateNumber: '59A112345',
      vehicleType: 'MOTORCYCLE',
      householdId: 'household-1',
      startDate: '2027-01-01',
    })
    expect(toRegisterRequest(form({ description: ' Xe đỏ ' })).description).toBe('Xe đỏ')
  })
})

describe('vehicle edit', () => {
  const original = { plateNumber: '59A112345', vehicleType: 'MOTORCYCLE' as const, description: '' }

  it('sends only the fields that changed', () => {
    expect(toUpdateRequest(original, { ...original })).toEqual({})
    expect(toUpdateRequest(original, { ...original, plateNumber: '59a1-999.99' })).toEqual({
      plateNumber: '59A199999',
    })
    expect(toUpdateRequest(original, { ...original, vehicleType: 'CAR' })).toEqual({
      vehicleType: 'CAR',
    })
  })

  it('validates the plate and description', () => {
    expect(validateVehicleEdit({ ...original, plateNumber: 'A1' }).plateNumber).toBeTruthy()
    expect(validateVehicleEdit(original)).toEqual({})
  })
})

describe('validateEndDate', () => {
  it('requires a date strictly after the registration start', () => {
    expect(validateEndDate('', '2027-01-01')).toBeTruthy()
    expect(validateEndDate('2027-01-01', '2027-01-01')).toBeTruthy()
    expect(validateEndDate('2026-12-31', '2027-01-01')).toBeTruthy()
    expect(validateEndDate('2027-02-01', '2027-01-01')).toBeUndefined()
  })
})
