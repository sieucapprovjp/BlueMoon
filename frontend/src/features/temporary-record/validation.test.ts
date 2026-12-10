import { describe, expect, it } from 'vitest'
import {
  EMPTY_FORM_VALUES,
  toAbsenceRequest,
  toResidenceRequest,
  validateEndDate,
  validateTemporaryRecord,
  type TemporaryRecordFormValues,
} from './validation'

const VALID: TemporaryRecordFormValues = {
  personId: 'person-1',
  householdId: '019ac400-0000-7000-8000-000000000002',
  apartmentId: 'apartment-1',
  startDate: '2026-11-10',
  expectedEndDate: '2026-11-20',
  place: '  Đà Nẵng  ',
  reason: '  Thăm gia đình ',
}

describe('temporary record validation', () => {
  it('requires every field of an empty absence form', () => {
    const errors = validateTemporaryRecord('absence', EMPTY_FORM_VALUES)

    expect(Object.keys(errors).sort()).toEqual(
      ['expectedEndDate', 'householdId', 'personId', 'place', 'reason', 'startDate'].sort(),
    )
  })

  it('also requires an apartment for a residence', () => {
    expect(validateTemporaryRecord('residence', { ...VALID, apartmentId: '' }).apartmentId).toBe(
      'Vui lòng chọn căn hộ.',
    )
    expect(validateTemporaryRecord('absence', { ...VALID, apartmentId: '' })).toEqual({})
  })

  it('requires the expected end to be after the start', () => {
    expect(
      validateTemporaryRecord('absence', { ...VALID, expectedEndDate: '2026-11-10' })
        .expectedEndDate,
    ).toBe('Ngày kết thúc dự kiến phải sau ngày bắt đầu.')
    expect(
      validateTemporaryRecord('absence', { ...VALID, expectedEndDate: '2026-11-09' })
        .expectedEndDate,
    ).toBeDefined()
  })

  it('treats whitespace-only text as blank and rejects a malformed household id', () => {
    const errors = validateTemporaryRecord('absence', {
      ...VALID,
      place: '   ',
      reason: ' ',
      householdId: 'abc',
    })

    expect(errors.place).toBeDefined()
    expect(errors.reason).toBeDefined()
    expect(errors.householdId).toBe('Mã hộ phải là UUID hợp lệ.')
  })

  it('builds contract request bodies with trimmed text', () => {
    expect(toAbsenceRequest(VALID)).toEqual({
      personId: 'person-1',
      householdId: '019ac400-0000-7000-8000-000000000002',
      startDate: '2026-11-10',
      expectedEndDate: '2026-11-20',
      destination: 'Đà Nẵng',
      reason: 'Thăm gia đình',
    })
    expect(toResidenceRequest(VALID)).toEqual({
      personId: 'person-1',
      householdId: '019ac400-0000-7000-8000-000000000002',
      apartmentId: 'apartment-1',
      startDate: '2026-11-10',
      expectedEndDate: '2026-11-20',
      previousLocation: 'Đà Nẵng',
      reason: 'Thăm gia đình',
    })
  })

  it('requires the actual end date to be after the start date', () => {
    expect(validateEndDate('', '2026-11-10')).toBeDefined()
    expect(validateEndDate('2026-11-10', '2026-11-10')).toBeDefined()
    expect(validateEndDate('2026-11-11', '2026-11-10')).toBeUndefined()
  })
})
