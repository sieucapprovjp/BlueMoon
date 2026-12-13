import { describe, expect, it } from 'vitest'
import {
  EMPTY_FORM_VALUES,
  toAbsenceRequest,
  toResidenceRequest,
  toUpdateBody,
  validateEndDate,
  validateTemporaryRecord,
  validateTemporaryRecordEdit,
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

  it('rejects dates that match the shape but do not exist', () => {
    expect(
      validateTemporaryRecord('absence', { ...VALID, startDate: '2026-02-30' }).startDate,
    ).toBe('Vui lòng chọn ngày bắt đầu.')
    expect(
      validateTemporaryRecord('absence', { ...VALID, expectedEndDate: '2026-13-01' })
        .expectedEndDate,
    ).toBe('Vui lòng chọn ngày kết thúc dự kiến.')
    expect(validateEndDate('2026-02-30', '2026-01-01')).toBe('Vui lòng chọn ngày kết thúc thực tế.')
    expect(
      validateTemporaryRecord('absence', {
        ...VALID,
        startDate: '2028-02-29',
        expectedEndDate: '2028-03-01',
      }),
    ).toEqual({})
  })

  it('requires the actual end date to be after the start date', () => {
    expect(validateEndDate('', '2026-11-10')).toBeDefined()
    expect(validateEndDate('2026-11-10', '2026-11-10')).toBeDefined()
    expect(validateEndDate('2026-11-11', '2026-11-10')).toBeUndefined()
  })
})

describe('record edit validation', () => {
  const original = {
    startDate: '2026-11-10',
    expectedEndDate: '2026-11-20',
    place: 'Đà Nẵng',
    reason: 'Thăm gia đình',
  }

  it('applies the registration rules to the editable fields only', () => {
    expect(
      validateTemporaryRecordEdit(
        'absence',
        { ...original, expectedEndDate: '2026-11-10' },
        original,
      ),
    ).toEqual({ expectedEndDate: 'Ngày kết thúc dự kiến phải sau ngày bắt đầu.' })
    expect(
      validateTemporaryRecordEdit('absence', { ...original, place: ' ', reason: '' }, original),
    ).toEqual({ place: 'Vui lòng nhập nơi đến.', reason: 'Vui lòng nhập lý do.' })
    expect(
      validateTemporaryRecordEdit('residence', { ...original, place: '' }, original).place,
    ).toBe('Vui lòng nhập nơi ở trước đây.')
  })

  it('refuses to save when nothing changed', () => {
    expect(validateTemporaryRecordEdit('absence', { ...original }, original)).toEqual({
      form: 'Chưa có thay đổi nào để lưu.',
    })
    expect(
      validateTemporaryRecordEdit('absence', { ...original, reason: '  Thăm gia đình ' }, original),
    ).toEqual({ form: 'Chưa có thay đổi nào để lưu.' })
  })

  it('sends only the changed fields under the kind-specific place name', () => {
    const edited = { ...original, expectedEndDate: '2026-11-25', place: ' Huế ' }
    expect(toUpdateBody('absence', edited, original)).toEqual({
      expectedEndDate: '2026-11-25',
      destination: 'Huế',
    })
    expect(toUpdateBody('residence', edited, original)).toEqual({
      expectedEndDate: '2026-11-25',
      previousLocation: 'Huế',
    })
    expect(toUpdateBody('absence', { ...original, reason: 'Khác' }, original)).toEqual({
      reason: 'Khác',
    })
  })
})
