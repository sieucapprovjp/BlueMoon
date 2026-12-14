import { describe, expect, it } from 'vitest'
import {
  EMPTY_VEHICLE_FORM,
  normalizePlate,
  toRegisterRequest,
  toUpdateRequest,
  validateEffectiveTo,
  validatePlate,
  validateVehicleEdit,
  validateVehicleForm,
  type VehicleFormValues,
} from './validation'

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
  it('uppercases and removes whitespace like the server, keeping other characters', () => {
    expect(normalizePlate('  59a1 123.45 ')).toBe('59A1123.45')
    expect(normalizePlate('30 f - 999.99')).toBe('30F-999.99')
  })
})

describe('validatePlate', () => {
  it('accepts any non-blank plate up to 32 characters after normalization', () => {
    expect(validatePlate('59A1-123.45')).toBeUndefined()
    expect(validatePlate('A'.repeat(32))).toBeUndefined()
  })

  it('rejects blank and overlong plates', () => {
    expect(validatePlate('   ')).toBeTruthy()
    expect(validatePlate('A'.repeat(33))).toBeTruthy()
  })
})

describe('validateVehicleForm', () => {
  it('accepts a complete registration', () => {
    expect(validateVehicleForm(form())).toEqual({})
  })

  it('reports every missing field', () => {
    const errors = validateVehicleForm(EMPTY_VEHICLE_FORM)
    expect(Object.keys(errors).sort()).toEqual([
      'householdId',
      'plateNumber',
      'startDate',
      'vehicleType',
    ])
  })
})

describe('toRegisterRequest', () => {
  it('sends the normalized plate and the exact contract fields', () => {
    expect(toRegisterRequest(form())).toEqual({
      plateNumber: '59A1-123.45',
      vehicleType: 'MOTORCYCLE',
      householdId: 'household-1',
      startDate: '2027-01-01',
    })
  })
})

describe('vehicle edit', () => {
  const original = { plateNumber: '59A1-123.45', vehicleType: 'MOTORCYCLE' as const }

  it('sends only the fields that changed', () => {
    expect(toUpdateRequest(original, { ...original })).toEqual({})
    expect(toUpdateRequest(original, { ...original, plateNumber: '59a1 999.99' })).toEqual({
      plateNumber: '59A1999.99',
    })
    expect(toUpdateRequest(original, { ...original, vehicleType: 'CAR' })).toEqual({
      vehicleType: 'CAR',
    })
  })

  it('validates the plate', () => {
    expect(validateVehicleEdit({ ...original, plateNumber: ' ' }).plateNumber).toBeTruthy()
    expect(validateVehicleEdit(original)).toEqual({})
  })
})

describe('validateEffectiveTo', () => {
  it('requires a date strictly after the registration start', () => {
    expect(validateEffectiveTo('', '2027-01-01')).toBeTruthy()
    expect(validateEffectiveTo('2027-01-01', '2027-01-01')).toBeTruthy()
    expect(validateEffectiveTo('2026-12-31', '2027-01-01')).toBeTruthy()
    expect(validateEffectiveTo('2027-02-01', '2027-01-01')).toBeUndefined()
  })
})
